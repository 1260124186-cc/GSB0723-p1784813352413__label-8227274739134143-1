package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体
 */
@Data
@TableName("t_operation_log")
public class OperationLog {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /** 操作用户ID */
    private Long userId;
    
    /** 用户类型(wx/admin) */
    private String userType;
    
    /** 操作模块 */
    private String module;
    
    /** 操作动作 */
    private String action;
    
    /** 操作内容 */
    private String content;
    
    /** 备注 */
    private String remark;
    
    /** IP地址 */
    private String ip;
    
    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
