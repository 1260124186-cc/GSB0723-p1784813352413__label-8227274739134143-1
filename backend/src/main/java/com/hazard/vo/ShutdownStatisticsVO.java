package com.hazard.vo;

import lombok.Data;

@Data
public class ShutdownStatisticsVO {
    private String windowNo;
    private String deviceCode;
    private String deviceName;
    private Integer totalCount;
    private Integer rectifyingCount;
    private Integer recheckingCount;
    private Integer acceptingCount;
    private Integer completedCount;
    private Integer overdueCount;
    private Integer focusTrackCount;
    private Integer highRiskCount;
}
