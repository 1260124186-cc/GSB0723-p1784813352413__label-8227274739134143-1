package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 隐患-法规关联实体类
 * 对应数据库表: t_hazard_regulation
 * 存储隐患与违反法规的多对多关系
 */
@Data
@TableName("t_hazard_regulation")
public class HazardRegulation implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 隐患ID - 关联t_hazard表
     */
    private Long hazardId;
    
    /**
     * 法规ID - 关联t_regulation表
     */
    private Long regulationId;
    
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
