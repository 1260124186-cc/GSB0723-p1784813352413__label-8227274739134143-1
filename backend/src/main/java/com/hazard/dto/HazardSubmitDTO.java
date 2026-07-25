package com.hazard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class HazardSubmitDTO {

    @NotBlank(message = "隐患描述不能为空")
    @Size(min = 10, max = 500, message = "隐患描述长度为10-500个字符")
    private String description;

    private String aiAnalysis;

    private List<String> imageUrls;

    private List<Long> regulationIds;

    private Long shutdownWindowId;

    private String windowNo;

    private String deviceCode;

    private String checkPoint;

    private Integer areaLevel;

    private Integer shutdownCategory;

    private Integer customDeadlineHours;

    private String factoryArea;

    private String hazardType;

    private Integer severity;
}
