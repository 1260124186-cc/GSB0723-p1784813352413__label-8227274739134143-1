package com.hazard.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 停工窗口视图对象
 */
@Data
public class ShutdownWindowVO {

    private Long id;
    private String windowNo;
    private String deviceCode;
    private String deviceName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private String statusName;
    private String description;
    private LocalDateTime createTime;
}
