package com.hazard.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 隐患列表查询条件DTO
 */
@Data
public class HazardQueryDTO {

    private Integer page = 1;
    private Integer size = 10;
    private Integer status;
    private String keyword;

    // 停工窗口筛选条件
    private String windowNo;
    private String deviceCode;
    private String areaLevel;
    private Integer keyTrack;
    private Integer overdue;
    private Integer highRisk;
    private String shutdownCategory;
    private Integer shutdownOnly;

    private LocalDate startDate;
    private LocalDate endDate;
}
