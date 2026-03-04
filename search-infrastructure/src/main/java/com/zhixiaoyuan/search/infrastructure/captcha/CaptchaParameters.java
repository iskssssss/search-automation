package com.zhixiaoyuan.search.infrastructure.captcha;

/**
 * 验证码参数
 * 
 * 封装不同类型验证码所需的参数
 * 
 * @author Search Automation Team
 */
public class CaptchaParameters {
    
    private final CaptchaType type;
    private final String siteKey;
    private final String pageUrl;
    private final String action;
    private final byte[] imageData;
    
    private CaptchaParameters(Builder builder) {
        this.type = builder.type;
        this.siteKey = builder.siteKey;
        this.pageUrl = builder.pageUrl;
        this.action = builder.action;
        this.imageData = builder.imageData;
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    // Getters
    
    public CaptchaType getType() {
        return type;
    }
    
    public String getSiteKey() {
        return siteKey;
    }
    
    public String getPageUrl() {
        return pageUrl;
    }
    
    public String getAction() {
        return action;
    }
    
    public byte[] getImageData() {
        return imageData;
    }
    
    /**
     * Builder 类
     */
    public static class Builder {
        private CaptchaType type;
        private String siteKey;
        private String pageUrl;
        private String action;
        private byte[] imageData;
        
        public Builder type(CaptchaType type) {
            this.type = type;
            return this;
        }
        
        public Builder siteKey(String siteKey) {
            this.siteKey = siteKey;
            return this;
        }
        
        public Builder pageUrl(String pageUrl) {
            this.pageUrl = pageUrl;
            return this;
        }
        
        public Builder action(String action) {
            this.action = action;
            return this;
        }
        
        public Builder imageData(byte[] imageData) {
            this.imageData = imageData;
            return this;
        }
        
        public CaptchaParameters build() {
            return new CaptchaParameters(this);
        }
    }
    
    @Override
    public String toString() {
        return "CaptchaParameters{" +
                "type=" + type +
                ", siteKey='" + siteKey + '\'' +
                ", pageUrl='" + pageUrl + '\'' +
                ", action='" + action + '\'' +
                ", hasImageData=" + (imageData != null && imageData.length > 0) +
                '}';
    }
}
