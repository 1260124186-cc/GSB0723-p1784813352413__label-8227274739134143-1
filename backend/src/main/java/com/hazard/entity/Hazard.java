package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 隐患实体类
 * 对应数据库表: t_hazard
 * 核心业务表,存储隐患信息及处理流程
 */
@Data
@TableName("t_hazard")
public class Hazard implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 隐患ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 隐患编号
     * 格式: HD + 年月日 + 4位序号
     * 例如: HD202402040001
     */
    private String hazardNo;

    /**
     * 上报人ID - 关联t_user表
     */
    private Long reporterId;

    /**
     * 厂区
     */
    private String factoryArea;

    /**
     * 隐患类型
     */
    private String hazardType;

    /**
     * 严重度
     * 1: 一般
     * 2: 较大
     * 3: 重大
     * 4: 特别重大
     */
    private Integer severity;

    /**
     * 审批状态
     * 0: 无需审批
     * 1: 待审批
     * 2: 审批中
     * 3: 已通过
     * 4: 已驳回
     */
    private Integer approvalStatus;

    /**
     * 当前审批层级
     */
    private Integer approvalLevel;

    /**
     * 闭环时长(小时)
     */
    private Integer closeDuration;

    /**
     * 隐患描述
     */
    private String description;

    /**
     * AI分析结果
     * JSON格式存储AI返回的分析内容
     */
    private String aiAnalysis;

    /**
     * 隐患状态
     * 0: 待处理 - 刚上报,等待推送
     * 1: 已推送 - 已推送至下一级
     * 2: 整改中 - 已指派整改人
     * 3: 待复查 - 整改完成,等待复查
     * 4: 待验收 - 复查通过,等待验收
     * 5: 已闭环 - 验收通过,流程结束
     * 6: 已驳回 - 复查/验收不通过
     */
    private Integer status;

    /**
     * 当前处理层级
     * 记录隐患当前推送到哪一级
     */
    private Integer currentLevel;

    /**
     * 当前处理人ID
     * 记录当前应该处理此隐患的用户
     */
    private Long assigneeId;

    /**
     * 整改说明
     */
    private String rectifyDesc;

    /**
     * 整改时间
     */
    private LocalDateTime rectifyTime;

    /**
     * 整改人ID
     */
    private Long rectifyUserId;

    /**
     * 复查结果
     * 0: 不通过
     * 1: 通过
     */
    private Integer reviewResult;

    /**
     * 复查备注
     */
    private String reviewRemark;

    /**
     * 复查人ID
     */
    private Long reviewUserId;

    /**
     * 复查时间
     */
    private LocalDateTime reviewTime;

    /**
     * 验收结果
     * 0: 不通过
     * 1: 通过
     */
    private Integer acceptResult;

    /**
     * 验收备注
     */
    private String acceptRemark;

    /**
     * 验收人ID
     */
    private Long acceptUserId;

    /**
     * 验收时间
     */
    private LocalDateTime acceptTime;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // ==================== 停工窗口联动闭环扩展字段 ====================

    /** 是否停工窗口隐患(0否 1是) */
    private Integer shutdownFlag;

    /** 停工窗口编号 JG-装置简称-YYYYMMDD-NN */
    private String windowNo;

    /** 装置简称(YLQ1/YLQ2/FCT/GY) */
    private String deviceCode;

    /** 区域等级(甲/乙/丙) */
    private String areaLevel;

    /** 检查点位 */
    private String checkPoint;

    /** 停工隐患分类(HOT_WORK/TEMP_ELEC/BLIND_PLATE/CONFINED_SPACE) */
    private String shutdownCategory;

    /** 是否高风险(0否 1是) */
    private Integer highRisk;

    /** 是否重点跟踪(0否 1是) */
    private Integer keyTrack;

    /** 主记录ID(0表示自身是主记录) */
    private Long parentHazardId;

    /** 合并键=window_no+日期+装置+点位+分类 */
    private String mergeKey;

    /** 整改时限 */
    private LocalDateTime rectifyDeadline;

    /** 整改时限是否手工指定(0自动 1手工) */
    private Integer manualDeadline;

    /** 是否逾期(0否 1是) */
    private Integer isOverdue;

    /** 复核状态(0无需 1待复核 2通过 3不通过) */
    private Integer recheckStatus;

    /** 复核人ID */
    private Long recheckUserId;

    /** 复核时间 */
    private LocalDateTime recheckTime;

    /** 复核备注/不通过原因 */
    private String recheckRemark;

    /** 48小时内复核不通过累计次数 */
    private Integer recheckFailCount;

    /** 最近一次复核不通过时间 */
    private LocalDateTime lastRecheckFailTime;

    /** 停工复查(非高风险复查阶段)连续不通过次数, 盲板/受限空间连续两次复查不过升级高风险 */
    private Integer reviewFailCount;
}
