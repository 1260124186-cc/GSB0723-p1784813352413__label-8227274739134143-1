package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 隐患复核记录实体类
 * 对应数据库表: t_hazard_recheck
 * 用于停工窗口高风险隐患整改后的复核环节(替代复查)
 */
@Data
@TableName("t_hazard_recheck")
public class HazardRecheck implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 记录ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 隐患ID
     */
    private Long hazardId;

    /**
     * 复核结果 (0不通过 1通过)
     */
    private Integer recheckResult;

    /**
     * 不通过原因/备注
     */
    private String reason;

    /**
     * 复核人ID
     */
    private Long recheckerId;

    /**
     * 复核人姓名
     */
    private String recheckerName;

    /**
     * 复核时间
     */
    private LocalDateTime recheckTime;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
