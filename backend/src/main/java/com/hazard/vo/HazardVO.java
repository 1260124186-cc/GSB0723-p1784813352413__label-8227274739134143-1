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

    // 验收信息
    private Long acceptUserId;
    private String acceptUserName;
    private LocalDateTime acceptTime;

    // 时间
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    // 关联数据
    private List<HazardImage> images;
    private List<Regulation> regulations;
}
