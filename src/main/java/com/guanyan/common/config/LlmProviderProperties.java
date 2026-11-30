package com.guanyan.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.ai")
public class LlmProviderProperties {
    private SecurityConfig security = new SecurityConfig();

    @Data
    public static class SecurityConfig {
        private String apiKeyEncryptionKey;
        private boolean allowFallbackEncryptionKey = true;
    }
}
