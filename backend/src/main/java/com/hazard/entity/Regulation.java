package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 法规实体类
 * 对应数据库表: t_regulation
 * 存储安全法规条款,用于AI分析结果关联
 */
@Data
@TableName("t_regulation")
public class Regulation implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 法规ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 法规编号
     * 例如: AQ-001, XF-001
     */
    private String code;
    
    /**
     * 法规标题
     */
    private String title;
    
    /**
     * 法规内容详情
     */
    private String content;
    
    /**
     * 法规分类
     * 例如: 作业安全、消防安全、设备安全、电气安全、化学品安全
     */
    private String category;
    
    /**
     * 状态
     * 0: 禁用
     * 1: 启用
     */
    private Integer status;
    
    /**
     * 排序序号
     */
    private Integer sortOrder;
    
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
