package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 厂区配置实体类
 * 对应数据库表: t_factory_area
 */
@Data
@TableName("t_factory_area")
public class FactoryArea implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 厂区ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 厂区编码
     */
    private String areaCode;

    /**
     * 厂区名称
     */
    private String areaName;

    /**
     * 描述
     */
    private String description;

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
