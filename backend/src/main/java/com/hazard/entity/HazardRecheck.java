package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("t_hazard_recheck")
public class HazardRecheck implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hazardId;

    private Integer recheckResult;

    private String recheckRemark;

    private Long recheckUserId;

    private String recheckUserName;

    private LocalDateTime recheckTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
