package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 隐患编号序列实体
 */
@Data
@TableName("t_hazard_sequence")
public class HazardSequence {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /** 日期键(yyyyMMdd) */
    @TableField("date_key")
    private String dateKey;
    
    /** 当前序号 */
    @TableField("current_seq")
    private Integer currentSeq;
    
    /** 创建时间 */
    private LocalDateTime createTime;
    
    /** 更新时间 */
    private LocalDateTime updateTime;
}
