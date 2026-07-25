package com.hazard.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * JWT配置属性
 * 从application.yml中读取jwt前缀的配置
 */
@Data
@Component
@Validated
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {
    
    /**
     * JWT密钥
     * 生产环境请使用复杂的随机字符串，至少32位
     */
    @NotBlank(message = "JWT密钥不能为空")
    private String secret;
    
    /**
     * Token过期时间（秒）
     * 默认7天
     */
    @Positive(message = "Token过期时间必须为正数")
    private long expiration = 604800;
    
    /**
     * Token前缀
     */
    private String prefix = "Bearer ";
    
    /**
     * 请求头名称
     */
    private String header = "Authorization";
    
    /**
     * 刷新Token的阈值（秒）
     * 当Token剩余有效期小于此值时，自动刷新
     */
    private long refreshThreshold = 86400;
    
    /**
     * 是否允许多端登录
     */
    private boolean allowMultiLogin = true;
}
