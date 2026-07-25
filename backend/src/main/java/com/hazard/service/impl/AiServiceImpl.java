package com.hazard.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hazard.common.BusinessException;
import com.hazard.common.ErrorCode;
import com.hazard.service.AiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

/**
 * AI服务实现类
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiServiceImpl implements AiService {
    
    private final ObjectMapper objectMapper;
    
    @Value("${ai.base-url:https://www.dmxapi.cn/v1}")
    private String baseUrl;
    
    @Value("${ai.api-key:}")
    private String apiKey;
    
    @Value("${ai.model:gemini-3-pro-preview}")
    private String model;
    
    @Override
    public Map<String, Object> analyzeImage(MultipartFile file) {
        log.info("开始AI分析图片: {}, 大小: {} bytes", file.getOriginalFilename(), file.getSize());
        long startTime = System.currentTimeMillis();
        
        // 检查API Key是否配置
        if (apiKey == null || apiKey.isEmpty() || apiKey.equals("your_api_key")) {
            log.warn("AI API Key未配置，返回默认结果");
            return createSafeResultMap();
        }
        
        try {
            // 将图片转为Base64
            String base64Image = toBase64(file);
            
            // 构建请求
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);
            
            // 构建请求体
            Map<String, Object> requestBody = buildRequestBody(base64Image);
            
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);
            
            // 调用API
            String apiUrl = baseUrl + "/chat/completions";
            log.debug("调用AI API: {}", apiUrl);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    apiUrl, HttpMethod.POST, request, String.class);
            
            log.debug("AI API响应状态: {}", response.getStatusCode());
            
            // 解析响应
            Map<String, Object> result = parseResponse(response.getBody());
            
            long costTime = System.currentTimeMillis() - startTime;
            log.info("AI分析完成, 耗时: {}ms", costTime);
            
            return result;
            
        } catch (IOException e) {
            log.error("图片处理失败", e);
            throw BusinessException.of(ErrorCode.AI_ANALYZE_ERROR, "图片处理失败: " + e.getMessage());
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            log.error("AI API调用失败, 状态码: {}, 响应: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw BusinessException.of(ErrorCode.AI_SERVICE_ERROR, "AI服务调用失败: " + e.getStatusCode());
        } catch (org.springframework.web.client.ResourceAccessException e) {
            log.error("AI API连接失败", e);
            throw BusinessException.of(ErrorCode.AI_SERVICE_ERROR, "AI服务连接失败，请稍后重试");
        } catch (Exception e) {
            log.error("AI分析异常", e);
            throw BusinessException.of(ErrorCode.AI_SERVICE_ERROR, "AI服务调用失败，请稍后重试");
        }
    }
    
    private String toBase64(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        String base64 = Base64.getEncoder().encodeToString(bytes);
        String contentType = file.getContentType();
        return "data:" + contentType + ";base64," + base64;
    }
    
    private Map<String, Object> buildRequestBody(String base64Image) {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", model);
        requestBody.put("max_tokens", 2000);
        
        List<Map<String, Object>> messages = new ArrayList<>();
        
        // 系统消息
        Map<String, Object> systemMessage = new HashMap<>();
        systemMessage.put("role", "system");
        systemMessage.put("content", 
            "你是一个专业的石油、医药化工行业安全检查专家。请分析图片中可能存在的安全隐患。\n" +
            "请严格按照以下JSON格式返回分析结果：\n" +
            "{\n" +
            "  \"hasHazard\": true或false,\n" +
            "  \"severity\": \"high\"或\"medium\"或\"low\"或\"safe\",\n" +
            "  \"hazards\": [\n" +
            "    {\n" +
            "      \"title\": \"隐患简短标题\",\n" +
            "      \"description\": \"详细描述该隐患的具体情况\",\n" +
            "      \"suggestion\": \"整改建议\"\n" +
            "    }\n" +
            "  ],\n" +
            "  \"regulations\": [\"违反的法规标题1\", \"违反的法规标题2\"]\n" +
            "}\n" +
            "如果图片中没有发现安全隐患，hasHazard设为false，hazards为空数组。\n" +
            "常见的安全法规标题包括：\n" +
            "- 消防安全类：消防通道畅通要求、灭火器配置要求、易燃物品存放规定、消防设施维护规定、防火分区要求\n" +
            "- 作业安全类：安全帽佩戴规定、安全带使用规定、防护手套佩戴规定、防护眼镜佩戴规定、劳保鞋穿戴规定、高处作业安全规定、动火作业安全规定、受限空间作业规定\n" +
            "- 设备安全类：设备安全防护装置、设备检修挂牌制度、压力容器安全要求、起重设备安全规定、管道标识规定\n" +
            "- 电气安全类：电气作业规定、临时用电规定、配电室管理规定、电气线路安全要求、防爆电气设备要求\n" +
            "- 化学品安全类：化学品存储规定、化学品泄漏处置、危险化学品标识、化学品使用规定、废弃化学品处置\n" +
            "- 安全标识类：安全标志设置规定、禁止标志设置要求、警告标志设置要求、指令标志设置要求、疏散标志设置要求\n" +
            "- 职业健康类：职业病防护设施、通风除尘要求、噪声防护要求、有毒有害气体防护\n" +
            "- 现场管理类：5S管理要求、物料堆放规定、废弃物管理规定、照明要求\n" +
            "请从上述法规标题中选择匹配的法规填入regulations数组。"
        );
        messages.add(systemMessage);
        
        // 用户消息
        Map<String, Object> userMessage = new HashMap<>();
        userMessage.put("role", "user");
        
        List<Map<String, Object>> content = new ArrayList<>();
        
        Map<String, Object> textPart = new HashMap<>();
        textPart.put("type", "text");
        textPart.put("text", "请分析这张图片中的安全隐患，并按要求的JSON格式返回结果。");
        content.add(textPart);
        
        Map<String, Object> imagePart = new HashMap<>();
        imagePart.put("type", "image_url");
        Map<String, String> imageUrl = new HashMap<>();
        imageUrl.put("url", base64Image);
        imagePart.put("image_url", imageUrl);
        content.add(imagePart);
        
        userMessage.put("content", content);
        messages.add(userMessage);
        
        requestBody.put("messages", messages);
        
        return requestBody;
    }
    
    private Map<String, Object> parseResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            
            if (root.has("error")) {
                String errorMessage = root.path("error").path("message").asText("未知错误");
                log.error("AI API返回错误: {}", errorMessage);
                throw BusinessException.of(ErrorCode.AI_SERVICE_ERROR, "AI分析失败: " + errorMessage);
            }
            
            JsonNode choices = root.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                String content = choices.get(0).path("message").path("content").asText();
                log.info("AI原始返回内容: {}", content);
                return parseAndStandardize(content);
            }
            
            return createSafeResultMap();
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析AI响应失败", e);
            return createSafeResultMap();
        }
    }

    
    /**
     * 解析AI返回内容并标准化为Map对象
     */
    private Map<String, Object> parseAndStandardize(String content) {
        try {
            log.info("开始解析AI返回内容，长度: {}", content.length());
            
            // 提取JSON部分
            String jsonStr = null;
            int start = content.indexOf("{");
            int end = content.lastIndexOf("}");
            
            if (start >= 0 && end > start) {
                jsonStr = content.substring(start, end + 1);
                log.info("提取的JSON字符串: {}", jsonStr);
            } else {
                log.warn("AI返回内容中没有找到JSON，原始内容: {}", content);
                return createResultFromTextMap(content);
            }
            
            JsonNode aiResult;
            try {
                jsonStr = cleanJsonString(jsonStr);
                aiResult = objectMapper.readTree(jsonStr);
            } catch (Exception e) {
                log.error("JSON解析失败: {}", e.getMessage());
                return createResultFromTextMap(content);
            }
            
            // 判断是否有隐患
            boolean hasHazard = false;
            String severity = "safe";
            List<Map<String, String>> hazardList = new ArrayList<>();
            List<String> regulations = new ArrayList<>();
            
            // 1. 检查 hasHazard 字段
            if (aiResult.has("hasHazard")) {
                hasHazard = aiResult.path("hasHazard").asBoolean(false);
            } else if (aiResult.has("has_hazard")) {
                hasHazard = aiResult.path("has_hazard").asBoolean(false);
            }
            
            // 2. 检查 severity 字段
            String severityStr = aiResult.path("severity").asText("");
            if (!severityStr.isEmpty()) {
                severity = mapSeverity(severityStr, severity);
            }
            
            // 3. 检查 hazards 数组
            JsonNode hazards = aiResult.path("hazards");
            if (hazards.isArray() && hazards.size() > 0) {
                hasHazard = true;
                for (JsonNode hazard : hazards) {
                    Map<String, String> item = new HashMap<>();
                    item.put("title", hazard.path("title").asText("安全隐患"));
                    item.put("description", hazard.path("description").asText(""));
                    item.put("suggestion", hazard.path("suggestion").asText(""));
                    
                    String level = hazard.path("severity").asText(hazard.path("level").asText(""));
                    if (!level.isEmpty()) {
                        severity = mapSeverity(level, severity);
                    }
                    
                    if (!item.get("description").isEmpty()) {
                        hazardList.add(item);
                    }
                }
            }
            
            // 4. 检查 regulations 数组
            JsonNode regs = aiResult.path("regulations");
            if (regs.isArray()) {
                for (JsonNode reg : regs) {
                    String regName = reg.asText("");
                    if (!regName.isEmpty()) {
                        regulations.add(regName);
                    }
                }
            }
            
            // 5. 兼容 image_analysis_summary
            String imageAnalysisSummary = aiResult.path("image_analysis_summary").asText("");
            if (!imageAnalysisSummary.isEmpty() && hazardList.isEmpty()) {
                hasHazard = true;
                Map<String, String> item = new HashMap<>();
                item.put("title", "图片分析结果");
                item.put("description", imageAnalysisSummary);
                item.put("suggestion", "");
                hazardList.add(item);
            }
            
            // 6. 兼容 description 单字段
            String singleDesc = aiResult.path("description").asText("");
            if (!singleDesc.isEmpty() && hazardList.isEmpty()) {
                hasHazard = true;
                Map<String, String> item = new HashMap<>();
                item.put("title", "安全隐患");
                item.put("description", singleDesc);
                item.put("suggestion", "");
                hazardList.add(item);
            }
            
            // 如果有隐患但没有描述，添加默认描述
            if (hasHazard && hazardList.isEmpty()) {
                Map<String, String> item = new HashMap<>();
                item.put("title", "潜在隐患");
                item.put("description", "检测到潜在安全隐患，请人工确认");
                item.put("suggestion", "建议现场检查确认");
                hazardList.add(item);
            }
            
            // 构建标准化结果
            Map<String, Object> result = new HashMap<>();
            result.put("hasHazard", hasHazard);
            result.put("severity", hasHazard ? (severity.equals("safe") ? "medium" : severity) : "safe");
            result.put("hazards", hazardList);
            result.put("regulations", regulations);
            
            log.info("AI分析标准化结果: hasHazard={}, severity={}, hazards={}, regulations={}", 
                    hasHazard, severity, hazardList.size(), regulations);
            
            return result;
            
        } catch (Exception e) {
            log.error("解析AI内容失败: {}", content, e);
            return createSafeResultMap();
        }
    }
    
    /**
     * 从纯文本创建结果Map
     */
    private Map<String, Object> createResultFromTextMap(String text) {
        Map<String, Object> result = new HashMap<>();
        result.put("hasHazard", true);
        result.put("severity", "medium");
        
        List<Map<String, String>> hazardList = new ArrayList<>();
        Map<String, String> item = new HashMap<>();
        item.put("title", "AI分析结果");
        item.put("description", text.trim());
        item.put("suggestion", "请根据分析结果进行整改");
        hazardList.add(item);
        
        result.put("hazards", hazardList);
        result.put("regulations", Collections.emptyList());
        
        return result;
    }
    
    /**
     * 清理JSON字符串
     */
    private String cleanJsonString(String json) {
        if (json == null) return "{}";
        json = json.replaceAll("```json\\s*", "");
        json = json.replaceAll("```\\s*", "");
        json = json.replaceAll("[\\x00-\\x1F]", " ");
        return json.trim();
    }
    
    /**
     * 映射危险等级
     */
    private String mapSeverity(String level, String currentSeverity) {
        String lowerLevel = level.toLowerCase();
        
        if (lowerLevel.contains("high") || lowerLevel.contains("严重") || 
            lowerLevel.contains("重大") || lowerLevel.contains("高")) {
            return "high";
        }
        if (lowerLevel.contains("medium") || lowerLevel.contains("中") || 
            lowerLevel.contains("一般")) {
            if (!"high".equals(currentSeverity)) {
                return "medium";
            }
        }
        if (lowerLevel.contains("low") || lowerLevel.contains("轻微") || lowerLevel.contains("低")) {
            if ("safe".equals(currentSeverity)) {
                return "low";
            }
        }
        
        return currentSeverity.equals("safe") ? "medium" : currentSeverity;
    }
    
    /**
     * 创建安全结果Map
     */
    private Map<String, Object> createSafeResultMap() {
        Map<String, Object> result = new HashMap<>();
        result.put("hasHazard", false);
        result.put("severity", "safe");
        result.put("hazards", Collections.emptyList());
        result.put("regulations", Collections.emptyList());
        return result;
    }
}
