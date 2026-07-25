package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 停工窗口实体类
 * 对应数据库表: t_shutdown_window
 * 窗口编号格式: JG-装置简称-YYYYMMDD-两位流水号
 */
@Data
@TableName("t_shutdown_window")
public class ShutdownWindow implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 窗口ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 窗口编号 (JG-装置简称-YYYYMMDD-两位流水号)
     */
    private String windowNo;

    /**
     * 装置简称 (YLQ1/YLQ2/FCT/GY)
     */
    private String deviceCode;

    /**
     * 装置名称
     */
    private String deviceName;

    /**
     * 停工开始时间
     */
    private LocalDateTime startTime;

    /**
     * 停工结束时间
     */
    private LocalDateTime endTime;

    /**
     * 状态 (0未开始 1进行中 2已结束)
     */
    private Integer status;

    /**
     * 描述
     */
    private String description;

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
}
