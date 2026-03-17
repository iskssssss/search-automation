package com.zhixiaoyuan.search.infrastructure.driver;

import org.springframework.stereotype.Component;

import java.util.Random;

/**
 * Stealth 脚本注入器
 * 
 * 生成反检测 JavaScript 脚本，规避常见的 WebDriver 检测手段
 * 
 * 设计特性 3：反爬对抗 - Stealth 脚本生成
 * 
 * 模块：search-infrastructure
 * 需求：3.4, 设计特性 3
 */
@Component
public class StealthScriptInjector {

    private final Random random = new Random();

    /**
     * 生成完整的 Stealth 脚本
     *
     * @return 完整的反检测 JavaScript 代码
     */
    public String generateStealthScript() {
        StringBuilder script = new StringBuilder();

        // 1. 掩盖 navigator.webdriver
        script.append(hideWebDriverProperty());
        script.append("\n\n");

        // 2. 随机化 Canvas 指纹
        script.append(randomizeCanvasFingerprint());
        script.append("\n\n");

        // 3. 随机化 WebGL 指纹
        script.append(randomizeWebGLFingerprint());
        script.append("\n\n");

        // 4. 伪造 Chrome 对象
        script.append(spoofChromeObject());
        script.append("\n\n");

        // 5. 伪造 Permissions API
        script.append(spoofPermissionsAPI());
        script.append("\n\n");

        // 6. 伪造 Plugins
        script.append(spoofPlugins());

        return script.toString();
    }

    /**
     * 掩盖 navigator.webdriver 属性
     * <p>
     * 许多网站通过检测 navigator.webdriver === true 来识别自动化工具
     */
    private String hideWebDriverProperty() {
        return """
                // 掩盖 navigator.webdriver
                Object.defineProperty(navigator, 'webdriver', {
                    get: () => undefined,
                    configurable: true
                });
                """;
    }

    /**
     * 随机化 Canvas 指纹（添加微小噪声）
     * <p>
     * Canvas 指纹是通过绘制图形并读取像素数据来生成唯一标识
     * 我们通过添加微小的随机噪声来改变指纹，但不影响视觉效果
     */
    private String randomizeCanvasFingerprint() {
        double noise = 0.0001 + (random.nextDouble() * 0.0009); // 0.0001 到 0.001 之间的噪声

        return String.format("""
                // 随机化 Canvas 指纹
                (function() {
                    const originalToDataURL = HTMLCanvasElement.prototype.toDataURL;
                    const originalToBlob = HTMLCanvasElement.prototype.toBlob;
                    const originalGetImageData = CanvasRenderingContext2D.prototype.getImageData;
                
                    const noise = %f;
                
                    // 添加噪声到像素数据
                    function addNoise(imageData) {
                        const data = imageData.data;
                        for (let i = 0; i < data.length; i += 4) {
                            data[i] = Math.min(255, data[i] + Math.floor(Math.random() * noise * 255));
                            data[i + 1] = Math.min(255, data[i + 1] + Math.floor(Math.random() * noise * 255));
                            data[i + 2] = Math.min(255, data[i + 2] + Math.floor(Math.random() * noise * 255));
                        }
                        return imageData;
                    }
                
                    // 重写 toDataURL
                    HTMLCanvasElement.prototype.toDataURL = function() {
                        const context = this.getContext('2d');
                        if (context) {
                            const imageData = context.getImageData(0, 0, this.width, this.height);
                            addNoise(imageData);
                            context.putImageData(imageData, 0, 0);
                        }
                        return originalToDataURL.apply(this, arguments);
                    };
                
                    // 重写 getImageData
                    CanvasRenderingContext2D.prototype.getImageData = function() {
                        const imageData = originalGetImageData.apply(this, arguments);
                        return addNoise(imageData);
                    };
                })();
                """, noise);
    }

    /**
     * 随机化 WebGL 指纹（随机 vendor/renderer）
     * <p>
     * WebGL 指纹通过 GPU 信息来识别设备
     * 我们伪造 vendor 和 renderer 信息
     */
    private String randomizeWebGLFingerprint() {
        String[] vendors = {
                "Intel Inc.",
                "NVIDIA Corporation",
                "AMD",
                "Google Inc. (Intel)",
                "Google Inc. (NVIDIA)"
        };

        String[] renderers = {
                "Intel Iris OpenGL Engine",
                "NVIDIA GeForce GTX 1060",
                "AMD Radeon RX 580",
                "ANGLE (Intel, Intel(R) UHD Graphics 630 Direct3D11 vs_5_0 ps_5_0)",
                "ANGLE (NVIDIA, NVIDIA GeForce GTX 1660 Ti Direct3D11 vs_5_0 ps_5_0)"
        };

        String vendor = vendors[random.nextInt(vendors.length)];
        String renderer = renderers[random.nextInt(renderers.length)];

        return String.format("""
                // 随机化 WebGL 指纹
                (function() {
                    const getParameter = WebGLRenderingContext.prototype.getParameter;
                    WebGLRenderingContext.prototype.getParameter = function(parameter) {
                        if (parameter === 37445) {
                            return '%s'; // UNMASKED_VENDOR_WEBGL
                        }
                        if (parameter === 37446) {
                            return '%s'; // UNMASKED_RENDERER_WEBGL
                        }
                        return getParameter.apply(this, arguments);
                    };
                
                    const getParameter2 = WebGL2RenderingContext.prototype.getParameter;
                    WebGL2RenderingContext.prototype.getParameter = function(parameter) {
                        if (parameter === 37445) {
                            return '%s';
                        }
                        if (parameter === 37446) {
                            return '%s';
                        }
                        return getParameter2.apply(this, arguments);
                    };
                })();
                """, vendor, renderer, vendor, renderer);
    }

    /**
     * 伪造 Chrome 对象
     * <p>
     * 真实的 Chrome 浏览器有 window.chrome 对象
     * 自动化工具通常缺少这个对象
     */
    private String spoofChromeObject() {
        return """
                // 伪造 Chrome 对象
                if (!window.chrome) {
                    window.chrome = {
                        runtime: {},
                        loadTimes: function() {},
                        csi: function() {},
                        app: {}
                    };
                }
                """;
    }

    /**
     * 伪造 Permissions API
     * <p>
     * 自动化工具的 Permissions API 行为与真实浏览器不同
     */
    private String spoofPermissionsAPI() {
        return """
                // 伪造 Permissions API
                if (navigator.permissions && navigator.permissions.query) {
                    const originalQuery = navigator.permissions.query;
                    navigator.permissions.query = function(parameters) {
                        if (parameters.name === 'notifications') {
                            return Promise.resolve({ state: 'prompt' });
                        }
                        return originalQuery.apply(this, arguments);
                    };
                }
                """;
    }

    /**
     * 伪造 Plugins（Chrome PDF Plugin/Viewer）
     * <p>
     * 真实浏览器通常有一些内置插件
     * 自动化工具的 navigator.plugins 通常为空
     */
    private String spoofPlugins() {
        return """
                // 伪造 Plugins
                Object.defineProperty(navigator, 'plugins', {
                    get: () => [
                        {
                            0: {type: "application/pdf", suffixes: "pdf", description: "Portable Document Format"},
                            description: "Portable Document Format",
                            filename: "internal-pdf-viewer",
                            length: 1,
                            name: "Chrome PDF Plugin"
                        },
                        {
                            0: {type: "application/x-google-chrome-pdf", suffixes: "pdf", description: "Portable Document Format"},
                            description: "Portable Document Format",
                            filename: "internal-pdf-viewer",
                            length: 1,
                            name: "Chrome PDF Viewer"
                        }
                    ]
                });
                
                Object.defineProperty(navigator, 'mimeTypes', {
                    get: () => [
                        {type: "application/pdf", suffixes: "pdf", description: "Portable Document Format"},
                        {type: "application/x-google-chrome-pdf", suffixes: "pdf", description: "Portable Document Format"}
                    ]
                });
                """;
    }
}
