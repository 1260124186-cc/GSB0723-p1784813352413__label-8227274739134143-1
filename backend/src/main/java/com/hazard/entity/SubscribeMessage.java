package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订阅消息记录实体类
 * 对应数据库表: t_subscribe_message
 * 记录微信订阅消息的发送情况
 */
@Data
@TableName("t_subscribe_message")
public class SubscribeMessage implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 接收用户ID
     */
    private Long userId;
    
    /**
     * 用户OpenID
     */
    private String openid;
    
    /**
     * 消息模板ID
     */
    private String templateId;
    
    /**
     * 关联的隐患ID
     */
    private Long hazardId;
    
    /**
     * 消息数据(JSON格式)
     */
    private String data;
    
    /**
     * 发送状态
     * 0: 待发送
     * 1: 已发送
     * 2: 发送失败
     */
    private Integer status;
    
    /**
     * 错误信息
     */
    private String errorMsg;
    
    /**
     * 发送时间
     */
    private LocalDateTime sendTime;
    
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
