package com.hazard.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * 微信小程序配置属性
 * 从application.yml中读取wechat前缀的配置
 */
@Data
@Component
@Validated
@ConfigurationProperties(prefix = "wechat")
public class WechatProperties {
    
    /**
     * 小程序AppID
     */
    @NotBlank(message = "微信AppID不能为空")
    private String appId;
    
    /**
     * 小程序AppSecret
     */
    @NotBlank(message = "微信AppSecret不能为空")
    private String appSecret;
    
    /**
     * 订阅消息模板ID
     */
    private String subscribeTemplateId;
    
    /**
     * 获取AccessToken的接口地址
     */
    private String tokenUrl = "https://api.weixin.qq.com/cgi-bin/token";
    
    /**
     * 登录凭证校验接口地址
     */
    private String code2SessionUrl = "https://api.weixin.qq.com/sns/jscode2session";
    
    /**
     * 发送订阅消息接口地址
     */
    private String subscribeMessageUrl = "https://api.weixin.qq.com/cgi-bin/message/subscribe/send";
}
