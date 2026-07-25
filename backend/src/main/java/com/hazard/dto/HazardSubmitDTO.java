package com.hazard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 隐患提交DTO
 */
@Data
public class HazardSubmitDTO {
    
    /**
     * 隐患描述
     */
    @NotBlank(message = "隐患描述不能为空")
    @Size(min = 10, max = 500, message = "隐患描述长度为10-500个字符")
    private String description;
    
    /**
     * AI分析结果
     */
    private String aiAnalysis;
    
    /**
     * 图片URL列表
     */
    private List<String> imageUrls;
    
    /**
     * 关联的法规ID列表
     */
    private List<Long> regulationIds;
}
