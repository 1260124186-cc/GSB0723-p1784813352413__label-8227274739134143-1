package com.hazard.vo;

import com.hazard.entity.HazardImage;
import com.hazard.entity.Regulation;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 隐患视图对象
 */
@Data
public class HazardVO {

    private Long id;
    private String hazardNo;
    private String description;
    private String aiAnalysis;
    private Integer status;
    private Integer currentLevel;

    // 厂区、类型、严重度
    private String factoryArea;
    private String hazardType;
    private Integer severity;
    private String severityName;

    // 审批信息
    private Integer approvalStatus;
    private String approvalStatusName;
    private Integer approvalLevel;

    // 闭环时长
    private Integer closeDuration;

    // 上报人信息
    private Long reporterId;
    private String reporterName;
    private Integer reporterLevel;

    // 处理人信息
    private Long assigneeId;
    private String assigneeName;

    // 整改信息
    private String rectifyDesc;
    private LocalDateTime rectifyTime;
    private Long rectifyUserId;
    private String rectifyUserName;

    // 复查信息
    private Long reviewUserId;
    private String reviewUserName;
    private LocalDateTime reviewTime;
    private Integer reviewResult;
    private String reviewRemark;

    // 验收信息
    private Long acceptUserId;
    private String acceptUserName;
    private LocalDateTime acceptTime;
    private Integer acceptResult;
    private String acceptRemark;

    // 时间
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    // 关联数据
    private List<HazardImage> images;
    private List<Regulation> regulations;

    // ==================== 停工窗口扩展 ====================

    private Integer shutdownFlag;
    private String windowNo;
    private String deviceCode;
    private String deviceName;
    private String areaLevel;
    private String checkPoint;
    private String shutdownCategory;
    private String shutdownCategoryName;
    private Integer highRisk;
    private Integer keyTrack;
    private Long parentHazardId;
    private String mergeKey;
    private LocalDateTime rectifyDeadline;
    private String rectifyDeadlineText;
    private Integer manualDeadline;
    /** 时限来源展示: "默认" / "手工" / "-" */
    private String deadlineSourceText;
    private Integer isOverdue;
    private String overdueDurationText;
    /** 记录类型: MAIN主记录 FOLLOWUP跟进记录 */
    private String recordType;
    private String recordTypeName;

    // 复核信息
    private Integer recheckStatus;
    private Long recheckUserId;
    private String recheckUserName;
    private LocalDateTime recheckTime;
    private String recheckRemark;
    private Integer recheckFailCount;
    private LocalDateTime lastRecheckFailTime;
    /** 最近一次复核结论(用于导出) */
    private String lastRecheckResultText;

    // 跟进列表
    private List<FollowupVO> followups;
    private Integer followupCount;

    // 流转时间线
    private List<TimelineVO> timeline;

    // 整改前后图片(停工窗口)
    private List<HazardImage> beforeRectifyImages;
    private List<HazardImage> afterRectifyImages;
}
