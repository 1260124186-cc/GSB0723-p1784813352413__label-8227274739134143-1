package com.hazard.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * AI服务配置属性
 * 从application.yml中读取ai前缀的配置
 */
@Data
@Component
@Validated
@ConfigurationProperties(prefix = "ai")
public class AiServiceProperties {
    
    /**
     * AI服务基础URL
     */
    @NotBlank(message = "AI服务地址不能为空")
    private String baseUrl;
    
    /**
     * API密钥
     */
    @NotBlank(message = "AI服务API Key不能为空")
    private String apiKey;
    
    /**
     * 使用的模型名称
     */
    private String model = "gemini-3-pro-preview";
    
    /**
     * 请求超时时间（秒）
     */
    private int timeout = 60;
    
    /**
     * 最大重试次数
     */
    private int maxRetries = 3;
    
    /**
     * 图片分析的系统提示词
     */
    private String systemPrompt = """
        你是一个专业的石油、医药化工行业安全检查专家。
        请分析图片中可能存在的安全隐患，并指出违反了哪些安全法规。
        请用JSON格式返回分析结果，格式如下：
        {
            "hasHazard": true/false,
            "description": "隐患描述",
            "severity": "high/medium/low",
            "regulations": [
                {"code": "法规编号", "title": "法规标题", "violation": "违规说明"}
            ],
            "suggestions": ["整改建议1", "整改建议2"]
        }
        """;
}
