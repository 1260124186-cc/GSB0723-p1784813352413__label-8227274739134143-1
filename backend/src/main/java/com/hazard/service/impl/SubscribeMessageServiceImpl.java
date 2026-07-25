package com.hazard.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hazard.service.SubscribeMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * 订阅消息服务实现类
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SubscribeMessageServiceImpl implements SubscribeMessageService {
    
    private final ObjectMapper objectMapper;
    
    @Value("${wechat.app-id:}")
    private String appId;
    
    @Value("${wechat.app-secret:}")
    private String appSecret;
    
    @Value("${wechat.subscribe-template-id:}")
    private String templateId;
    
    /** 缓存的AccessToken */
    private String accessToken;
    /** AccessToken过期时间 */
    private long tokenExpireTime = 0;
    
    @Override
    @Async
    public void sendHazardNotification(String openid, String hazardNo, String title, String content) {
        if (openid == null || openid.isEmpty()) {
            log.warn("openid为空，无法发送订阅消息");
            return;
        }
        
        if (templateId == null || templateId.isEmpty()) {
            log.warn("订阅消息模板ID未配置");
            return;
        }
        
        try {
            String token = getAccessToken();
            if (token == null) {
                log.error("获取AccessToken失败");
                return;
            }
            
            // 构建请求
            String url = "https://api.weixin.qq.com/cgi-bin/message/subscribe/send?access_token=" + token;
            
            Map<String, Object> message = new HashMap<>();
            message.put("touser", openid);
            message.put("template_id", templateId);
            message.put("miniprogram_state", "trial"); // developer, trial, formal
            message.put("lang", "zh_CN");
            
            // 构建数据
            Map<String, Object> data = new HashMap<>();
            data.put("character_string1", Map.of("value", hazardNo));
            data.put("thing2", Map.of("value", truncate(title, 20)));
            data.put("thing3", Map.of("value", truncate(content, 20)));
            data.put("time4", Map.of("value", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))));
            
            message.put("data", data);
            
            // 发送请求
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<String> request = new HttpEntity<>(objectMapper.writeValueAsString(message), headers);
            
            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);
            
            log.info("发送订阅消息结果: {}", response.getBody());
            
        } catch (Exception e) {
            log.error("发送订阅消息失败", e);
        }
    }
    
    /**
     * 获取AccessToken
     */
    private synchronized String getAccessToken() {
        // 检查缓存
        if (accessToken != null && System.currentTimeMillis() < tokenExpireTime) {
            return accessToken;
        }
        
        try {
            String url = String.format(
                    "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                    appId, appSecret
            );
            
            RestTemplate restTemplate = new RestTemplate();
            String response = restTemplate.getForObject(url, String.class);
            
            Map<String, Object> result = objectMapper.readValue(response, Map.class);
            
            if (result.containsKey("access_token")) {
                accessToken = (String) result.get("access_token");
                int expiresIn = (Integer) result.get("expires_in");
                // 提前5分钟过期
                tokenExpireTime = System.currentTimeMillis() + (expiresIn - 300) * 1000L;
                log.info("获取AccessToken成功，有效期: {}秒", expiresIn);
                return accessToken;
            } else {
                log.error("获取AccessToken失败: {}", response);
                return null;
            }
            
        } catch (Exception e) {
            log.error("获取AccessToken异常", e);
            return null;
        }
    }
    
    /**
     * 截断字符串
     */
    private String truncate(String str, int maxLength) {
        if (str == null) return "";
        if (str.length() <= maxLength) return str;
        return str.substring(0, maxLength - 3) + "...";
    }
}
