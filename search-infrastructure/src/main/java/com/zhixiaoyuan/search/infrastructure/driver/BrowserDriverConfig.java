package com.zhixiaoyuan.search.infrastructure.driver;

import com.zhixiaoyuan.search.common.enums.BrowserType;
import com.zhixiaoyuan.search.common.enums.DeviceType;

import java.util.HashMap;
import java.util.Map;

/**
 * 浏览器驱动配置类
 * 
 * 封装浏览器启动所需的所有配置参数，包括：
 * - 浏览器类型和版本
 * - 无头模式和反检测配置
 * - 设备模拟配置
 * - 代理配置
 * - 用户数据目录
 * 
 * 模块：search-infrastructure
 * 需求：3.3, 3.4, 3.5, 3.6, 1.6
 */
public class BrowserDriverConfig {
    
    /**
     * 浏览器类型（默认 Chrome）
     */
    private BrowserType browserType = BrowserType.CHROME;
    
    /**
     * 是否启用无头模式（默认 false）
     */
    private boolean headless = false;
    
    /**
     * 是否启用 Stealth 模式（反检测）（默认 true）
     */
    private boolean stealthEnabled = true;
    
    /**
     * 设备类型（默认桌面）
     */
    private DeviceType deviceType = DeviceType.DESKTOP;
    
    /**
     * 自定义 User-Agent（可选，为 null 时使用设备类型的默认值）
     */
    private String userAgent;
    
    /**
     * 自定义窗口宽度（可选，为 null 时使用设备类型的默认值）
     */
    private Integer windowWidth;
    
    /**
     * 自定义窗口高度（可选，为 null 时使用设备类型的默认值）
     */
    private Integer windowHeight;
    
    /**
     * 代理服务器地址（格式：host:port，可选）
     */
    private String proxyHost;
    
    /**
     * 代理服务器端口（可选）
     */
    private Integer proxyPort;
    
    /**
     * 代理用户名（可选）
     */
    private String proxyUsername;
    
    /**
     * 代理密码（可选）
     */
    private String proxyPassword;
    
    /**
     * 用户数据目录路径（可选，用于保留 Cookie 和会话）
     */
    private String userDataDir;
    
    /**
     * 额外的浏览器参数（可选）
     */
    private Map<String, String> additionalArguments = new HashMap<>();
    
    /**
     * 额外的实验性选项（可选）
     */
    private Map<String, Object> experimentalOptions = new HashMap<>();
    
    /**
     * 页面加载超时时间（秒）
     */
    private long pageLoadTimeout = 30;
    
    /**
     * 脚本执行超时时间（秒）
     */
    private long scriptTimeout = 30;
    
    /**
     * 隐式等待超时时间（秒）
     */
    private long implicitWaitTimeout = 0;
    
    // Getters and Setters
    
    public BrowserType getBrowserType() {
        return browserType;
    }
    
    public void setBrowserType(BrowserType browserType) {
        this.browserType = browserType;
    }
    
    public boolean isHeadless() {
        return headless;
    }
    
    public void setHeadless(boolean headless) {
        this.headless = headless;
    }
    
    public boolean isStealthEnabled() {
        return stealthEnabled;
    }
    
    public void setStealthEnabled(boolean stealthEnabled) {
        this.stealthEnabled = stealthEnabled;
    }
    
    public DeviceType getDeviceType() {
        return deviceType;
    }
    
    public void setDeviceType(DeviceType deviceType) {
        this.deviceType = deviceType;
    }
    
    public String getUserAgent() {
        return userAgent != null ? userAgent : deviceType.getDefaultUserAgent();
    }
    
    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }
    
    public int getWindowWidth() {
        return windowWidth != null ? windowWidth : deviceType.getDefaultWidth();
    }
    
    public void setWindowWidth(Integer windowWidth) {
        this.windowWidth = windowWidth;
    }
    
    public int getWindowHeight() {
        return windowHeight != null ? windowHeight : deviceType.getDefaultHeight();
    }
    
    public void setWindowHeight(Integer windowHeight) {
        this.windowHeight = windowHeight;
    }
    
    public String getProxyHost() {
        return proxyHost;
    }
    
    public void setProxyHost(String proxyHost) {
        this.proxyHost = proxyHost;
    }
    
    public Integer getProxyPort() {
        return proxyPort;
    }
    
    public void setProxyPort(Integer proxyPort) {
        this.proxyPort = proxyPort;
    }
    
    public String getProxyUsername() {
        return proxyUsername;
    }
    
    public void setProxyUsername(String proxyUsername) {
        this.proxyUsername = proxyUsername;
    }
    
    public String getProxyPassword() {
        return proxyPassword;
    }
    
    public void setProxyPassword(String proxyPassword) {
        this.proxyPassword = proxyPassword;
    }
    
    public String getUserDataDir() {
        return userDataDir;
    }
    
    public void setUserDataDir(String userDataDir) {
        this.userDataDir = userDataDir;
    }
    
    public Map<String, String> getAdditionalArguments() {
        return additionalArguments;
    }
    
    public void setAdditionalArguments(Map<String, String> additionalArguments) {
        this.additionalArguments = additionalArguments;
    }
    
    public void addArgument(String key, String value) {
        this.additionalArguments.put(key, value);
    }
    
    public Map<String, Object> getExperimentalOptions() {
        return experimentalOptions;
    }
    
    public void setExperimentalOptions(Map<String, Object> experimentalOptions) {
        this.experimentalOptions = experimentalOptions;
    }
    
    public void addExperimentalOption(String key, Object value) {
        this.experimentalOptions.put(key, value);
    }
    
    public long getPageLoadTimeout() {
        return pageLoadTimeout;
    }
    
    public void setPageLoadTimeout(long pageLoadTimeout) {
        this.pageLoadTimeout = pageLoadTimeout;
    }
    
    public long getScriptTimeout() {
        return scriptTimeout;
    }
    
    public void setScriptTimeout(long scriptTimeout) {
        this.scriptTimeout = scriptTimeout;
    }
    
    public long getImplicitWaitTimeout() {
        return implicitWaitTimeout;
    }
    
    public void setImplicitWaitTimeout(long implicitWaitTimeout) {
        this.implicitWaitTimeout = implicitWaitTimeout;
    }
    
    /**
     * 判断是否配置了代理
     */
    public boolean hasProxy() {
        return proxyHost != null && !proxyHost.isEmpty() && proxyPort != null;
    }
    
    /**
     * 判断代理是否需要认证
     */
    public boolean hasProxyAuth() {
        return hasProxy() && proxyUsername != null && !proxyUsername.isEmpty();
    }
    
    /**
     * 获取完整的代理地址（格式：host:port）
     */
    public String getFullProxyAddress() {
        if (!hasProxy()) {
            return null;
        }
        return proxyHost + ":" + proxyPort;
    }
    
    /**
     * 创建默认配置的构建器
     */
    public static Builder builder() {
        return new Builder();
    }
    
    /**
     * 配置构建器
     */
    public static class Builder {
        private final BrowserDriverConfig config = new BrowserDriverConfig();
        
        public Builder browserType(BrowserType browserType) {
            config.setBrowserType(browserType);
            return this;
        }
        
        public Builder headless(boolean headless) {
            config.setHeadless(headless);
            return this;
        }
        
        public Builder stealthEnabled(boolean stealthEnabled) {
            config.setStealthEnabled(stealthEnabled);
            return this;
        }
        
        public Builder deviceType(DeviceType deviceType) {
            config.setDeviceType(deviceType);
            return this;
        }
        
        public Builder userAgent(String userAgent) {
            config.setUserAgent(userAgent);
            return this;
        }
        
        public Builder windowSize(int width, int height) {
            config.setWindowWidth(width);
            config.setWindowHeight(height);
            return this;
        }
        
        public Builder proxy(String host, int port) {
            config.setProxyHost(host);
            config.setProxyPort(port);
            return this;
        }
        
        public Builder proxyAuth(String username, String password) {
            config.setProxyUsername(username);
            config.setProxyPassword(password);
            return this;
        }
        
        public Builder userDataDir(String userDataDir) {
            config.setUserDataDir(userDataDir);
            return this;
        }
        
        public Builder pageLoadTimeout(long seconds) {
            config.setPageLoadTimeout(seconds);
            return this;
        }
        
        public Builder scriptTimeout(long seconds) {
            config.setScriptTimeout(seconds);
            return this;
        }
        
        public Builder implicitWaitTimeout(long seconds) {
            config.setImplicitWaitTimeout(seconds);
            return this;
        }
        
        public BrowserDriverConfig build() {
            return config;
        }
    }


    /**
     * 创建带有代理配置的新实例（不可变模式）
     *
     * @param proxyAddress 代理地址（格式：host:port）
     * @return 新的配置实例
     */
    public BrowserDriverConfig withProxy(String proxyAddress) {
        if (proxyAddress == null || proxyAddress.isEmpty()) {
            return this;
        }

        String[] parts = proxyAddress.split(":");
        if (parts.length != 2) {
            throw new IllegalArgumentException("代理地址格式错误，应为 host:port: " + proxyAddress);
        }

        BrowserDriverConfig newConfig = new BrowserDriverConfig();
        newConfig.browserType = this.browserType;
        newConfig.headless = this.headless;
        newConfig.stealthEnabled = this.stealthEnabled;
        newConfig.deviceType = this.deviceType;
        newConfig.userAgent = this.userAgent;
        newConfig.windowWidth = this.windowWidth;
        newConfig.windowHeight = this.windowHeight;
        newConfig.proxyHost = parts[0];
        newConfig.proxyPort = Integer.parseInt(parts[1]);
        newConfig.proxyUsername = this.proxyUsername;
        newConfig.proxyPassword = this.proxyPassword;
        newConfig.userDataDir = this.userDataDir;
        newConfig.additionalArguments = new HashMap<>(this.additionalArguments);
        newConfig.experimentalOptions = new HashMap<>(this.experimentalOptions);
        newConfig.pageLoadTimeout = this.pageLoadTimeout;
        newConfig.scriptTimeout = this.scriptTimeout;
        newConfig.implicitWaitTimeout = this.implicitWaitTimeout;

        return newConfig;
    }

}
