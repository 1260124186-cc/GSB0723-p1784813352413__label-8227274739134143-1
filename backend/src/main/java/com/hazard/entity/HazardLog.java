package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 隐患操作日志实体
 */
@Data
@TableName("t_hazard_log")
public class HazardLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 隐患ID */
    private Long hazardId;

    /** 操作用户ID */
    private Long userId;

    /** 操作用户姓名(冗余) */
    private String userName;

    /** 操作类型 */
    private String action;

    /** 操作内容 */
    private String content;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
