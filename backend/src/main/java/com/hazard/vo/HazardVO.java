package com.hazard.vo;

import com.hazard.entity.HazardImage;
import com.hazard.entity.Regulation;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class HazardVO {

    private Long id;
    private String hazardNo;
    private Integer recordType;
    private String recordTypeText;
    private Long shutdownWindowId;
    private String windowNo;
    private String deviceCode;
    private String deviceName;
    private String checkPoint;
    private Integer areaLevel;
    private String areaLevelText;
    private Integer shutdownCategory;
    private String shutdownCategoryText;
    private Integer isHighRisk;
    private Integer isFocusTrack;
    private Long parentHazardId;
    private LocalDateTime deadline;
    private String deadlineText;
    private Integer isOverdue;
    private String overdueDurationText;
    private Integer reviewFailCount;
    private Integer recheckResult;
    private String recheckResultText;
    private String recheckRemark;
    private Long recheckUserId;
    private String recheckUserName;
    private LocalDateTime recheckTime;
    private Integer recheckFailCount;

    private String description;
    private String aiAnalysis;
    private Integer status;
    private String statusText;
    private String statusClass;
    private Integer currentLevel;

    private String factoryArea;
    private String hazardType;
    private Integer severity;
    private String severityName;

    private Integer approvalStatus;
    private String approvalStatusName;
    private Integer approvalLevel;

    private Integer closeDuration;

    private Long reporterId;
    private String reporterName;
    private Integer reporterLevel;

    private Long assigneeId;
    private String assigneeName;

    private String rectifyDesc;
    private LocalDateTime rectifyTime;
    private Long rectifyUserId;
    private String rectifyUserName;

    private Integer reviewResult;
    private String reviewRemark;
    private Long reviewUserId;
    private String reviewUserName;
    private LocalDateTime reviewTime;

    private Integer acceptResult;
    private String acceptRemark;
    private Long acceptUserId;
    private String acceptUserName;
    private LocalDateTime acceptTime;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    private List<HazardImage> images;
    private List<HazardImage> beforeImages;
    private List<HazardImage> afterImages;
    private List<HazardImage> rectifyImages;
    private List<Regulation> regulations;
    private List<FollowUpVO> followUps;
    private List<RecheckRecordVO> recheckRecords;

    /** 跟进次数 */
    private Integer followUpCount;

    /** 最近一次合并结论（并入/拒绝新开） */
    private String lastMergeConclusion;

    /** 合并请求状态: null非合并触发, 0待判断, 1已并入, 2已拒绝 */
    private Integer mergeStatus;

    /** 合并请求列表（主记录展示其下所有合并请求） */
    private List<MergeRequestVO> mergeRequests;

    /** 完整时间线（按操作日志+跟进+复查+复核真实回放） */
    private List<TimelineEventVO> timeline;
}
