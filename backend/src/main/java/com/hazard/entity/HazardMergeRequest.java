package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 隐患合并请求实体（待合并判断）
 * 同点位再次上报时先创建待合并记录，由值班长确认并入或新开
 */
@Data
@TableName("t_hazard_merge_request")
public class HazardMergeRequest {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 新上报的隐患ID */
    private Long newHazardId;

    /** 目标主记录ID(可能并入的主记录) */
    private Long targetMainHazardId;

    /** 窗口编号 */
    private String windowNo;

    /** 装置代码 */
    private String deviceCode;

    /** 检查点位 */
    private String checkPoint;

    /** 停工隐患分类 */
    private Integer shutdownCategory;

    /** 上报日期(yyyy-MM-dd) */
    private String reportDate;

    /** 上报人ID */
    private Long reporterId;

    /** 上报人姓名(冗余) */
    private String reporterName;

    /** 新上报的隐患描述 */
    private String newDescription;

    /** 状态: 0待判断 1已并入 2已拒绝(新开主记录) */
    private Integer status;

    /** 处理人ID(值班长) */
    private Long handlerId;

    /** 处理人姓名 */
    private String handlerName;

    /** 处理结论/意见 */
    private String conclusion;

    /** 处理时间 */
    private LocalDateTime handleTime;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
