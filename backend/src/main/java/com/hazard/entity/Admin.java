package com.hazard.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 管理员实体类
 * 对应数据库表: t_admin
 * 存储Web后台管理员信息
 */
@Data
@TableName("t_admin")
public class Admin implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 管理员ID - 主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 登录用户名 - 唯一
     */
    private String username;
    
    /**
     * 登录密码 - BCrypt加密存储
     */
    private String password;
    
    /**
     * 管理员姓名
     */
    private String name;
    
    /**
     * 手机号码
     */
    private String phone;
    
    /**
     * 账号状态
     * 0: 禁用
     * 1: 启用
     */
    private Integer status;
    
    /**
     * 最后登录时间
     */
    private LocalDateTime lastLoginTime;
    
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
