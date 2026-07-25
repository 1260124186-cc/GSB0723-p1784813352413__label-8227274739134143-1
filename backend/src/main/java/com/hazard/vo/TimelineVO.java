package com.hazard.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 隐患流转时间线节点VO
 * 统一从 t_hazard_log 转换而来, 用于管理后台详情页展示完整流转时间线
 */
@Data
public class TimelineVO {

    private Long id;
    private String action;
    private String actionName;
    private Long userId;
    private String userName;
    private String content;
    private String remark;
    private LocalDateTime createTime;
    private String createTimeText;
}
