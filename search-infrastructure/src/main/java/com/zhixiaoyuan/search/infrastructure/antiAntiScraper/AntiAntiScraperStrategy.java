package com.zhixiaoyuan.search.infrastructure.antiAntiScraper;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Random;

/**
 * 反反爬虫策略管理器
 *
 * 功能：
 * 1. User-Agent 轮换
 * 2. 请求间隔随机化
 * 3. Cookie 管理
 * 4. 浏览器指纹随机化
 * 5. 设备模拟
 *
 * 策略类型：
 * - AGGRESSIVE: 保守策略（适合大量请求）
 * - BALANCED: 平衡策略（默认）
 * - STEALTH: 隐身策略（最高反检测能力）
 */
@Service
public class AntiAntiScraperStrategy {

    private static final Logger logger = LoggerFactory.getLogger(AntiAntiScraperStrategy.class);

    private final Random random = new Random();

    // User-Agent 池（不同设备和浏览器版本）
    private static final List<String> USER_AGENTS = List.of(
            // Chrome on Windows
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/118.0.0.0 Safari/537.36",

            // Chrome on macOS
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.0.0 Safari/537.36",

            // Chrome on Linux
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",

            // Firefox
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:109.0) Gecko/20100101 Firefox/120.0",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10.15; rv:109.0) Gecko/20100101 Firefox/120.0",

            // Safari
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.1 Safari/605.1.15",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.6 Safari/605.1.15"
    );

    // 请求间隔配置（秒）
    private static final int MIN_INTERVAL = 1;
    private static final int MAX_INTERVAL = 3;

    // 策略枚举
    public enum Strategy {
        AGGRESSIVE,  // 保守：较短间隔，较少随机性
        BALANCED,    // 平衡：默认设置
        STEALTH      // 隐身：最长间隔，最高随机性
    }

    /**
     * 应用反反爬虫策略
     *
     * @param driver   浏览器驱动
     * @param strategy 策略类型
     */
    public void applyStrategy(BrowserDriver driver, Strategy strategy) {
        logger.debug("应用反反爬虫策略: {}", strategy);

        // 1. 应用随机 User-Agent
        applyRandomUserAgent(driver, strategy);

        // 2. 随机化浏览器指纹（如果支持）
        randomizeFingerprint(driver, strategy);

        // 3. 设置随机请求间隔
        setRandomDelay(strategy);
    }

    /**
     * 应用随机 User-Agent
     */
    private void applyRandomUserAgent(BrowserDriver driver, Strategy strategy) {
        try {
            // 根据策略选择 User-Agent
            String userAgent = selectUserAgent(strategy);

            // 如果驱动支持设置 User-Agent
            if (driver instanceof UserAgentCapable) {
                ((UserAgentCapable) driver).setUserAgent(userAgent);
                logger.debug("已设置 User-Agent: {}", userAgent.substring(0, 50) + "...");
            } else {
                logger.debug("驱动不支持 User-Agent 设置");
            }

        } catch (Exception e) {
            logger.warn("应用 User-Agnet 时出错: {}", e.getMessage());
        }
    }

    /**
     * 随机化浏览器指纹
     */
    private void randomizeFingerprint(BrowserDriver driver, Strategy strategy) {
        try {
            // 如果驱动支持指纹随机化
            if (driver instanceof FingerprintCapable) {
                ((FingerprintCapable) driver).randomizeCanvasFingerprint();
                ((FingerprintCapable) driver).randomizeWebGLFingerprint();
                logger.debug("已随机化浏览器指纹");
            }

        } catch (Exception e) {
            logger.warn("随机化指纹时出错: {}", e.getMessage());
        }
    }

    /**
     * 设置随机延迟
     */
    private void setRandomDelay(Strategy strategy) {
        try {
            // 根据策略调整延迟范围
            int minDelay = MIN_INTERVAL;
            int maxDelay = MAX_INTERVAL;

            switch (strategy) {
                case AGGRESSIVE:
                    minDelay = 0;
                    maxDelay = 1;
                    break;
                case BALANCED:
                    minDelay = 1;
                    maxDelay = 3;
                    break;
                case STEALTH:
                    minDelay = 2;
                    maxDelay = 5;
                    break;
            }

            // 添加随机抖动
            int delay = minDelay + random.nextInt(maxDelay - minDelay + 1);
            if (delay > 0) {
                Thread.sleep(delay * 1000L);
                logger.debug("等待 {} 秒", delay);
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.debug("延迟被中断");
        } catch (Exception e) {
            logger.warn("设置延迟时出错: {}", e.getMessage());
        }
    }

    /**
     * 选择 User-Agent
     */
    private String selectUserAgent(Strategy strategy) {
        // STEALTH 策略更频繁轮换 User-Agent
        if (strategy == Strategy.STEALTH && random.nextBoolean()) {
            return USER_AGENTS.get(random.nextInt(USER_AGENTS.size()));
        }

        // 默认使用 Chrome Windows 版本
        return USER_AGENTS.get(0);
    }

    /**
     * 获取适合的 Cookie
     */
    public String getCookieForEngine(String engineName, Strategy strategy) {
        // TODO: 实现 Cookie 池管理
        // 返回适合该搜索引擎的 Cookie
        return "";
    }

    /**
     * 标记请求成功
     */
    public void markRequestSuccess(String engineName, Strategy strategy) {
        // TODO: 根据成功率调整策略
        logger.debug("标记请求成功: {} - {}", engineName, strategy);
    }

    /**
     * 标记请求失败
     */
    public void markRequestFailure(String engineName, Strategy strategy, String reason) {
        // TODO: 根据失败率调整策略
        logger.warn("标记请求失败: {} - {} - {}", engineName, strategy, reason);

        // 如果连续失败，自动升级策略
        if (strategy != Strategy.STEALTH) {
            logger.info("升级反反爬虫策略");
            // 这里应该通知调用方使用更严格的策略
        }
    }

    // ==================== 接口定义 ====================

    /**
     * 支持 User-Agent 设置的驱动接口
     */
    public interface UserAgentCapable {
        void setUserAgent(String userAgent);
    }

    /**
     * 支持指纹随机化的驱动接口
     */
    public interface FingerprintCapable {
        void randomizeCanvasFingerprint();

        void randomizeWebGLFingerprint();
    }
}