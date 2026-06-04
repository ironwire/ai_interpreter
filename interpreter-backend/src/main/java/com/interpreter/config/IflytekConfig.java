package com.interpreter.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "iflytek")
public class IflytekConfig {
    private String appId;
    private String apiKey;
    private String apiSecret;
    private String wsUrl;
}
