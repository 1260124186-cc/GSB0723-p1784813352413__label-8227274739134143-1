package com.hazard.dto;

import lombok.Data;

/**
 * 管理后台隐患列表查询条件
 * 停工窗口筛选：窗口编号、装置、区域等级、是否重点跟踪、是否逾期
 */
@Data
public class HazardQueryDTO {

    /** 状态筛选 */
    private Integer status;

    /** 关键词(编号/描述/上报人) */
    private String keyword;

    /** 停工窗口编号 */
    private String windowNo;

    /** 装置简称 */
    private String deviceCode;

    /** 区域等级 */
    private Integer areaLevel;

    /** 是否重点跟踪(1=是) */
    private Integer keyTrack;

    /** 是否逾期(1=已逾期) */
    private Integer overdue;

    /** 是否仅停工窗口隐患(1=仅停工) */
    private Integer shutdownOnly;

    /** 严重度 */
    private Integer severity;

    /** 厂区 */
    private String factoryArea;

    /** 上报开始日期(yyyy-MM-dd，含当天) */
    private String startDate;

    /** 上报结束日期(yyyy-MM-dd，含当天) */
    private String endDate;
}
