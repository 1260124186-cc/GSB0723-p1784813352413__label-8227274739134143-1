package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审批流配置实体类
 * 对应数据库表: t_approval_config
 */
@Data
@TableName("t_approval_config")
public class ApprovalConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 配置ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 严重度
     * 1: 一般
     * 2: 较大
     * 3: 重大
     * 4: 特别重大
     */
    private Integer severity;

    /**
     * 审批层级
     */
    private Integer approvalLevel;

    /**
     * 需要的用户层级
     */
    private Integer requiredLevel;

    /**
     * 层级名称
     */
    private String levelName;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 状态
     * 0: 禁用
     * 1: 启用
     */
    private Integer status;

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
