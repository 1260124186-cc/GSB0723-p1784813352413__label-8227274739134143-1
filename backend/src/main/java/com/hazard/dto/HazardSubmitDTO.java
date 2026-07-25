package com.hazard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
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

    // ==================== 停工窗口相关(可选，仅停工提报时传) ====================

    /**
     * 停工窗口ID (传则为停工窗口隐患)
     */
    private Long shutdownWindowId;

    /**
     * 区域等级 (1甲类 2乙类 3丙类 4公用工程)
     */
    private Integer areaLevel;

    /**
     * 检查点位
     */
    private String checkPoint;

    /**
     * 停工隐患分类 (1动火隔离 2临时用电 3盲板标识 4受限空间监护)
     */
    private Integer shutdownCategory;

    /**
     * 手工指定整改时限(可选)
     */
    private LocalDateTime deadlineTime;
}
