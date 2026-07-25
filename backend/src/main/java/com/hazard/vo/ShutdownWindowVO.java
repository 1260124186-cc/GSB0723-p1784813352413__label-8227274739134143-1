package com.hazard.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ShutdownWindowVO {
    private Long id;
    private String windowNo;
    private String deviceCode;
    private String deviceName;
    private LocalDateTime startTime;
    private String startTimeText;
    private LocalDateTime endTime;
    private String endTimeText;
    private Integer status;
    private String description;
    private LocalDateTime createTime;
}
