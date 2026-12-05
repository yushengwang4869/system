package com.smartquote.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "smartquote.jwt")
public class JwtProperties {

    private String secret;
    private long expireHours = 8;
}
