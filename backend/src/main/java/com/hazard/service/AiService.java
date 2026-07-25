package com.hazard.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * AI服务接口
 */
public interface AiService {
    
    /**
     * 分析图片
     * @param file 图片文件
     * @return 分析结果Map对象
     */
    Map<String, Object> analyzeImage(MultipartFile file);
}
