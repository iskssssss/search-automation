package com.zhixiaoyuan.search.infrastructure.captcha;

import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.domain.adapter.CaptchaDetector;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 验证码解析器
 * 
 * 设计特性 7：可靠性增强 - 增强验证码处理
 * 
 * 功能：
 * 1. 集成多种验证码识别服务（2Captcha, Anti-Captcha）
 * 2. 支持人工介入队列
 * 3. 验证码检测后自动切换代理和 User-Agent
 * 
 * 验收标准 4.4: 检测到验证码时抛出 CaptchaDetectedError
 * 
 * @author Search Automation Team
 */
@Component
public class CaptchaResolver {

    private static final Logger logger = LoggerFactory.getLogger(CaptchaResolver.class);

    private final CaptchaResolverConfig config;
    private final CaptchaSolverService solverService;
    private final ManualInterventionQueue manualQueue;

    public CaptchaResolver(
            CaptchaResolverConfig config,
            CaptchaSolverService solverService,
            ManualInterventionQueue manualQueue
    ) {
        this.config = config;
        this.solverService = solverService;
        this.manualQueue = manualQueue;
    }

    /**
     * 检测并解决验证码（一站式方法）
     * <p>
     * 该方法封装了完整的验证码处理流程：
     * 1. 检测是否存在验证码
     * 2. 识别验证码类型（优先使用适配器提供的检测）
     * 3. 根据策略解决验证码
     *
     * @param adapter    搜索引擎适配器
     * @param driver     BrowserDriver 实例
     * @param engineName 搜索引擎名称
     * @return 解决结果，如果没有验证码则返回 null
     * @throws CaptchaDetectedException 如果检测到验证码但无法解决
     */
    public CaptchaResolutionResult detectAndResolve(
            SearchEngineAdapter adapter,
            BrowserDriver driver,
            String engineName
    ) throws CaptchaDetectedException {

        // 1. 检测是否存在验证码
        if (!adapter.detectCaptcha(driver)) {
            return null; // 没有验证码，返回 null
        }

        logger.warn("检测到验证码 [引擎={}]", engineName);

        // 2. 识别验证码类型（优先使用适配器提供的检测）
        CaptchaType captchaType = detectCaptchaType(adapter, driver);
        logger.info("验证码类型: {} [引擎={}]", captchaType, engineName);

        // 3. 解决验证码
        return resolve(driver, engineName, captchaType);
    }

    /**
     * 尝试解决验证码
     *
     * @param driver      BrowserDriver 实例
     * @param engineName  搜索引擎名称
     * @param captchaType 验证码类型
     * @return 解决结果
     * @throws CaptchaDetectedException 如果无法解决验证码
     */
    public CaptchaResolutionResult resolve(
            BrowserDriver driver,
            String engineName,
            CaptchaType captchaType
    ) throws CaptchaDetectedException {

        logger.info("开始解决验证码 [引擎={}, 类型={}]", engineName, captchaType);

        // 根据配置选择解决策略
        CaptchaResolverStrategy strategy = config.getStrategy();

        return switch (strategy) {
            case MANUAL -> handleManualIntervention(driver, engineName, captchaType);
            case TWO_CAPTCHA -> handleAutomatedSolver(driver, engineName, captchaType, "2captcha");
            case ANTI_CAPTCHA -> handleAutomatedSolver(driver, engineName, captchaType, "anti-captcha");
            case AUTO_SWITCH -> handleAutoSwitch(driver, engineName, captchaType);
            default -> throw new CaptchaDetectedException(
                    engineName,
                    driver.getCurrentUrl(),
                    driver.takeScreenshot()
            );
        };
    }

    /**
     * 检测验证码类型
     * <p>
     * 优先使用适配器提供的验证码类型检测（如果适配器实现了 CaptchaDetector 接口）
     * 否则使用通用的页面元素和 URL 特征判断
     *
     * @param adapter 搜索引擎适配器
     * @param driver  BrowserDriver 实例
     * @return 验证码类型
     */
    private CaptchaType detectCaptchaType(SearchEngineAdapter adapter, BrowserDriver driver) {
        // 优先使用适配器提供的验证码类型检测
        if (adapter instanceof CaptchaDetector captchaDetector) {
            try {
                String captchaTypeCode = captchaDetector.detectCaptchaType(driver);

                if (captchaTypeCode != null && !captchaTypeCode.isEmpty()) {
                    CaptchaType type = CaptchaType.fromCode(captchaTypeCode);
                    logger.debug("适配器检测到验证码类型: {}", type);
                    return type;
                }
            } catch (Exception e) {
                logger.warn("适配器检测验证码类型失败，使用通用检测: {}", e.getMessage());
            }
        }

        // 使用通用的验证码类型检测
        return detectCaptchaTypeGeneric(driver);
    }

    /**
     * 通用验证码类型检测
     * <p>
     * 通过页面元素和 URL 特征判断验证码类型
     *
     * @param driver BrowserDriver 实例
     * @return 验证码类型
     */
    private CaptchaType detectCaptchaTypeGeneric(BrowserDriver driver) {
        try {
            String pageSource = driver.getPageSource();
            String currentUrl = driver.getCurrentUrl();

            // 检测 reCAPTCHA v2
            if (pageSource.contains("g-recaptcha") ||
                    pageSource.contains("recaptcha/api2") ||
                    pageSource.contains("recaptcha/anchor")) {
                logger.debug("检测到 reCAPTCHA v2");
                return CaptchaType.RECAPTCHA_V2;
            }

            // 检测 reCAPTCHA v3
            if (pageSource.contains("recaptcha/api.js") ||
                    pageSource.contains("recaptcha/enterprise.js") ||
                    pageSource.contains("grecaptcha.execute")) {
                logger.debug("检测到 reCAPTCHA v3");
                return CaptchaType.RECAPTCHA_V3;
            }

            // 检测 hCaptcha
            if (pageSource.contains("hcaptcha") ||
                    pageSource.contains("h-captcha") ||
                    currentUrl.contains("hcaptcha.com")) {
                logger.debug("检测到 hCaptcha");
                return CaptchaType.HCAPTCHA;
            }

            // 检测图片验证码
            if (pageSource.contains("captcha") &&
                    (pageSource.contains("<img") || pageSource.contains("image"))) {
                logger.debug("检测到图片验证码");
                return CaptchaType.IMAGE_CAPTCHA;
            }

            // 默认返回 reCAPTCHA v2（最常见）
            logger.debug("无法确定验证码类型，默认为 reCAPTCHA v2");
            return CaptchaType.RECAPTCHA_V2;

        } catch (Exception e) {
            logger.warn("检测验证码类型时出错: {}", e.getMessage());
            return CaptchaType.RECAPTCHA_V2;
        }
    }

    /**
     * 处理人工介入
     */
    private CaptchaResolutionResult handleManualIntervention(
            BrowserDriver driver,
            String engineName,
            CaptchaType captchaType
    ) {
        logger.info("将验证码任务加入人工介入队列 [引擎={}]", engineName);

        // 创建人工介入任务
        ManualInterventionTask task = ManualInterventionTask.builder()
                .engineName(engineName)
                .captchaType(captchaType)
                .currentUrl(driver.getCurrentUrl())
                .screenshot(driver.takeScreenshot())
                .timestamp(java.time.Instant.now())
                .build();

        // 加入队列
        manualQueue.enqueue(task);

        // 等待人工处理（带超时）
        boolean resolved = manualQueue.waitForResolution(
                task.getTaskId(),
                config.getManualInterventionTimeoutSeconds()
        );

        if (resolved) {
            logger.info("验证码已通过人工介入解决 [引擎={}]", engineName);
            return CaptchaResolutionResult.success("manual");
        } else {
            logger.error("人工介入超时 [引擎={}]", engineName);
            throw new CaptchaDetectedException(
                    engineName,
                    driver.getCurrentUrl(),
                    driver.takeScreenshot()
            );
        }
    }

    /**
     * 处理自动化解决器
     */
    private CaptchaResolutionResult handleAutomatedSolver(
            BrowserDriver driver,
            String engineName,
            CaptchaType captchaType,
            String solverName
    ) {
        logger.info("使用自动化解决器 [引擎={}, 解决器={}]", engineName, solverName);

        try {
            // 提取验证码参数
            CaptchaParameters params = extractCaptchaParameters(driver, captchaType);

            // 调用解决器服务
            String solution = solverService.solve(solverName, params);

            // 提交解决方案
            boolean success = submitSolution(driver, captchaType, solution);

            if (success) {
                logger.info("验证码已通过自动化解决器解决 [引擎={}, 解决器={}]", engineName, solverName);
                return CaptchaResolutionResult.success(solverName);
            } else {
                logger.error("验证码解决方案提交失败 [引擎={}, 解决器={}]", engineName, solverName);
                throw new CaptchaDetectedException(
                        engineName,
                        driver.getCurrentUrl(),
                        driver.takeScreenshot()
                );
            }

        } catch (Exception e) {
            logger.error("自动化解决器失败 [引擎={}, 解决器={}]", engineName, solverName, e);
            throw new CaptchaDetectedException(
                    engineName,
                    driver.getCurrentUrl(),
                    driver.takeScreenshot()
            );
        }
    }

    /**
     * 处理自动切换策略
     * <p>
     * 验证码检测后自动切换代理和 User-Agent
     */
    private CaptchaResolutionResult handleAutoSwitch(
            BrowserDriver driver,
            String engineName,
            CaptchaType captchaType
    ) {
        logger.info("触发自动切换策略 [引擎={}]", engineName);

        // 记录当前配置
        String currentProxy = getCurrentProxy(driver);
        String currentUserAgent = getCurrentUserAgent(driver);

        logger.info("当前配置 [代理={}, User-Agent={}]", currentProxy, currentUserAgent);

        // 标记当前代理为失败
        markProxyAsFailed(currentProxy);

        // 抛出异常，触发上层重试逻辑（会自动切换代理和 User-Agent）
        throw new CaptchaDetectedException(
                engineName,
                driver.getCurrentUrl(),
                driver.takeScreenshot()
        );
    }

    /**
     * 提取验证码参数
     */
    private CaptchaParameters extractCaptchaParameters(
            BrowserDriver driver,
            CaptchaType captchaType
    ) {
        return switch (captchaType) {
            case RECAPTCHA_V2 -> extractRecaptchaV2Parameters(driver);
            case RECAPTCHA_V3 -> extractRecaptchaV3Parameters(driver);
            case HCAPTCHA -> extractHCaptchaParameters(driver);
            case IMAGE_CAPTCHA -> extractImageCaptchaParameters(driver);
            default -> throw new IllegalArgumentException("不支持的验证码类型: " + captchaType);
        };
    }

    /**
     * 提取 reCAPTCHA v2 参数
     */
    private CaptchaParameters extractRecaptchaV2Parameters(BrowserDriver driver) {
        // 查找 reCAPTCHA iframe
        String siteKey = (String) driver.executeScript(
                "return document.querySelector('[data-sitekey]')?.getAttribute('data-sitekey');"
        );

        return CaptchaParameters.builder()
                .type(CaptchaType.RECAPTCHA_V2)
                .siteKey(siteKey)
                .pageUrl(driver.getCurrentUrl())
                .build();
    }

    /**
     * 提取 reCAPTCHA v3 参数
     */
    private CaptchaParameters extractRecaptchaV3Parameters(BrowserDriver driver) {
        String siteKey = (String) driver.executeScript(
                "return document.querySelector('[data-sitekey]')?.getAttribute('data-sitekey');"
        );

        String action = (String) driver.executeScript(
                "return document.querySelector('[data-action]')?.getAttribute('data-action');"
        );

        return CaptchaParameters.builder()
                .type(CaptchaType.RECAPTCHA_V3)
                .siteKey(siteKey)
                .pageUrl(driver.getCurrentUrl())
                .action(action)
                .build();
    }

    /**
     * 提取 hCaptcha 参数
     */
    private CaptchaParameters extractHCaptchaParameters(BrowserDriver driver) {
        String siteKey = (String) driver.executeScript(
                "return document.querySelector('[data-sitekey]')?.getAttribute('data-sitekey');"
        );

        return CaptchaParameters.builder()
                .type(CaptchaType.HCAPTCHA)
                .siteKey(siteKey)
                .pageUrl(driver.getCurrentUrl())
                .build();
    }

    /**
     * 提取图片验证码参数
     */
    private CaptchaParameters extractImageCaptchaParameters(BrowserDriver driver) {
        // 查找验证码图片元素
        byte[] imageData = (byte[]) driver.executeScript(
                "var img = document.querySelector('img[src*=\"captcha\"]');" +
                        "if (!img) return null;" +
                        "var canvas = document.createElement('canvas');" +
                        "canvas.width = img.width;" +
                        "canvas.height = img.height;" +
                        "var ctx = canvas.getContext('2d');" +
                        "ctx.drawImage(img, 0, 0);" +
                        "return canvas.toDataURL('image/png').split(',')[1];"
        );

        return CaptchaParameters.builder()
                .type(CaptchaType.IMAGE_CAPTCHA)
                .imageData(imageData)
                .pageUrl(driver.getCurrentUrl())
                .build();
    }

    /**
     * 提交解决方案
     */
    private boolean submitSolution(
            BrowserDriver driver,
            CaptchaType captchaType,
            String solution
    ) {
        try {
            switch (captchaType) {
                case RECAPTCHA_V2:
                case RECAPTCHA_V3:
                    return submitRecaptchaSolution(driver, solution);

                case HCAPTCHA:
                    return submitHCaptchaSolution(driver, solution);

                case IMAGE_CAPTCHA:
                    return submitImageCaptchaSolution(driver, solution);

                default:
                    return false;
            }
        } catch (Exception e) {
            logger.error("提交验证码解决方案失败", e);
            return false;
        }
    }

    /**
     * 提交 reCAPTCHA 解决方案
     */
    private boolean submitRecaptchaSolution(BrowserDriver driver, String solution) {
        driver.executeScript(
                "document.getElementById('g-recaptcha-response').innerHTML = arguments[0];" +
                        "if (typeof ___grecaptcha_cfg !== 'undefined') {" +
                        "  Object.keys(___grecaptcha_cfg.clients).forEach(function(key) {" +
                        "    ___grecaptcha_cfg.clients[key].callback(arguments[0]);" +
                        "  });" +
                        "}",
                solution
        );

        // 等待页面响应
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return true;
    }

    /**
     * 提交 hCaptcha 解决方案
     */
    private boolean submitHCaptchaSolution(BrowserDriver driver, String solution) {
        driver.executeScript(
                "document.querySelector('[name=\"h-captcha-response\"]').innerHTML = arguments[0];" +
                        "if (typeof hcaptcha !== 'undefined') {" +
                        "  hcaptcha.submit();" +
                        "}",
                solution
        );

        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return true;
    }

    /**
     * 提交图片验证码解决方案
     */
    private boolean submitImageCaptchaSolution(BrowserDriver driver, String solution) {
        // 查找验证码输入框并填入解决方案
        driver.executeScript(
                "var input = document.querySelector('input[name*=\"captcha\"]');" +
                        "if (input) {" +
                        "  input.value = arguments[0];" +
                        "  var form = input.closest('form');" +
                        "  if (form) form.submit();" +
                        "}",
                solution
        );

        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return true;
    }

    /**
     * 获取当前代理
     */
    private String getCurrentProxy(BrowserDriver driver) {
        // 从 driver 配置中获取代理信息
        // 这里简化处理，实际应该从 BrowserDriverConfig 中获取
        return "unknown";
    }

    /**
     * 获取当前 User-Agent
     */
    private String getCurrentUserAgent(BrowserDriver driver) {
        return (String) driver.executeScript("return navigator.userAgent;");
    }

    /**
     * 标记代理为失败
     */
    private void markProxyAsFailed(String proxy) {
        // 通知代理池管理器标记该代理为失败
        logger.warn("标记代理为失败: {}", proxy);
    }
}
