package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("t_hazard_follow_up")
public class HazardFollowUp implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long mainHazardId;

    private Long reporterId;

    private String reporterName;

    private LocalDateTime reportTime;

    private String supplementaryDesc;

    private String imageUrls;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
