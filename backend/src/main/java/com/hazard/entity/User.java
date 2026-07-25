package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户实体类
 * 对应数据库表: t_user
 * 存储微信小程序用户信息
 */
@Data
@TableName("t_user")
public class User implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 用户ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 微信OpenID - 用户在小程序的唯一标识
     */
    private String openid;
    
    /**
     * 微信UnionID - 同一开放平台下的唯一标识
     */
    private String unionId;
    
    /**
     * 用户昵称
     */
    private String nickname;
    
    /**
     * 用户头像URL
     */
    private String avatar;
    
    /**
     * 手机号码
     */
    private String phone;
    
    /**
     * 用户层级(1-5级)
     * 1级为最低,5级为最高
     * 隐患推送按层级逐级向上
     */
    private Integer level;
    
    /**
     * 用户状态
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
