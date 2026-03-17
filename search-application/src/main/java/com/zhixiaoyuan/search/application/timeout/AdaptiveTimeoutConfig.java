package com.zhixiaoyuan.search.application.timeout;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 自适应超时配置
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Setter
@Configuration
@ConfigurationProperties(prefix = "search.automation.timeout")
public class AdaptiveTimeoutConfig {

    private boolean adaptive = true;
    @Getter
    private long minSeconds = 10;
    @Getter
    private long maxSeconds = 60;
    @Getter
    private long defaultSeconds = 30;
    @Getter
    private double safetyFactor = 2.0;
    @Getter
    private double alpha = 0.3;
    @Getter
    private int minSamples = 10;

    public boolean isEnabled() {
        return adaptive;
    }

}
