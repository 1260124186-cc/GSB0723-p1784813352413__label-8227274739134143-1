package com.hazard.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 隐患操作日志视图对象
 * 用于详情页流转时间线展示
 */
@Data
public class HazardLogVO {

    private Long id;
    private Long hazardId;
    private Long userId;
    private String userName;
    private String action;
    private String actionName;
    private String content;
    private String remark;
    private LocalDateTime createTime;
}
