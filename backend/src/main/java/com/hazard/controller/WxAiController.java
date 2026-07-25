package com.hazard.controller;

import com.hazard.common.Result;
import com.hazard.service.AiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 微信小程序AI分析控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/wx/ai")
@RequiredArgsConstructor
public class WxAiController {
    
    private final AiService aiService;
    
    /**
     * AI分析图片
     * 调用AI接口分析图片中的安全隐患
     * 
     * @param file 图片文件
     * @return AI分析结果（直接返回Map对象，避免双重JSON编码）
     */
    @PostMapping("/analyze")
    public Result<Map<String, Object>> analyze(@RequestParam("file") MultipartFile file) {
        log.info("AI分析图片请求, 文件名: {}, 大小: {} bytes", 
                file.getOriginalFilename(), file.getSize());
        Map<String, Object> analysis = aiService.analyzeImage(file);
        return Result.success(analysis);
    }
}
