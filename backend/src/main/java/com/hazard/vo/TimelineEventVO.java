package com.hazard.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 时间线事件VO - 按真实操作回放每次流转
 */
@Data
public class TimelineEventVO {

    /** 事件类型: create/follow_up/rectify/recheck/review/accept/merge_request/merge_approve/merge_reject */
    private String action;

    /** 事件显示名称 */
    private String actionName;

    /** 操作人姓名 */
    private String userName;

    /** 操作人ID */
    private Long userId;

    /** 事件时间 */
    private LocalDateTime time;

    /** 事件时间文本 */
    private String timeText;

    /** 事件内容/描述 */
    private String content;

    /** 事件结果(通过/不通过/并入/拒绝等) */
    private String result;

    /** 排序序号 */
    private Integer sortOrder;
}
