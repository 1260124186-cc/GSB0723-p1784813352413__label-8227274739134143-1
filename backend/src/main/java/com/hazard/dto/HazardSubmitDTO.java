package com.hazard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 隐患提交DTO
 * 停工窗口字段为可选: 非停工场景下这些字段不传即可保持原有行为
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

    // ==================== 停工窗口联动闭环扩展 ====================

    /**
     * 是否停工窗口隐患(前端显式传 true 才走停工窗口逻辑, 默认false)
     */
    private Boolean shutdown;

    /**
     * 停工窗口编号 JG-装置简称-YYYYMMDD-NN
     */
    private String windowNo;

    /**
     * 装置简称 YLQ1/YLQ2/FCT/GY
     */
    private String deviceCode;

    /**
     * 区域等级 甲/乙/丙
     */
    private String areaLevel;

    /**
     * 检查点位
     */
    private String checkPoint;

    /**
     * 停工隐患分类 HOT_WORK/TEMP_ELEC/BLIND_PLATE/CONFINED_SPACE
     */
    private String shutdownCategory;

    /**
     * 手工指定的整改时限(可选, 仅停工场景下生效; 放宽需班组长以上)
     */
    private LocalDateTime manualDeadline;

    /**
     * 跟进补充描述(仅在合并到已有主记录时使用)
     */
    private String supplementDesc;
}
