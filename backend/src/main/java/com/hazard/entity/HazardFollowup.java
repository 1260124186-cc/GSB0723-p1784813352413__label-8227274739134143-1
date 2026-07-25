package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 停工窗口隐患跟进记录实体
 * 对应数据库表: t_hazard_followup
 * 停工窗口下同日同点位同分类的重复上报, 不新建主记录, 而是挂在主记录下作为跟进
 */
@Data
@TableName("t_hazard_followup")
public class HazardFollowup implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 主隐患ID(主记录) */
    private Long hazardId;

    /** 停工窗口编号(冗余便于查询) */
    private String windowNo;

    /** 跟进上报人ID */
    private Long reporterId;

    /** 跟进上报时间 */
    private LocalDateTime reportTime;

    /** 补充描述 */
    private String supplementDesc;

    /** 现场照片JSON数组 */
    private String imageUrls;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
