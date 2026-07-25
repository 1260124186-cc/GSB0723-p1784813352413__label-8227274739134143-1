package com.hazard.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 合并请求VO
 */
@Data
public class MergeRequestVO {

    private Long id;

    private Long newHazardId;

    private Long targetMainHazardId;

    private String windowNo;

    private String deviceCode;

    private String checkPoint;

    private Integer shutdownCategory;

    private String shutdownCategoryText;

    private String reportDate;

    private Long reporterId;

    private String reporterName;

    private String newDescription;

    /** 0待判断 1已并入 2已拒绝 */
    private Integer status;

    private String statusText;

    private Long handlerId;

    private String handlerName;

    private String conclusion;

    private LocalDateTime handleTime;

    private LocalDateTime createTime;

    /** 新上报隐患的编号（关联展示用） */
    private String newHazardNo;

    /** 目标主记录编号 */
    private String targetHazardNo;
}
