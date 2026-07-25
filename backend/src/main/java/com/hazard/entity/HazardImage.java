package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 隐患图片实体类
 * 对应数据库表: t_hazard_image
 * 存储隐患上报图片和整改图片
 */
@Data
@TableName("t_hazard_image")
public class HazardImage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 图片ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 隐患ID - 关联t_hazard表
     */
    private Long hazardId;

    /**
     * 图片URL
     */
    private String imageUrl;

    /**
     * 图片类型
     * 1: 上报图片 - 用户上报隐患时上传
     * 2: 整改图片 - 整改完成后上传的对比图片
     */
    private Integer type;

    /**
     * 图片分类
     * 0: 默认
     * 1: 上报图片
     * 2: 整改图片(通用)
     * 3: 整改前对比图片
     * 4: 整改后对比图片
     */
    private Integer imageCategory;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
