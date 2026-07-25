package com.hazard.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户视图对象
 * 返回给前端的用户信息,不包含敏感数据
 */
@Data
public class UserVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /** 用户ID */
    private Long id;
    
    /** 昵称 */
    private String nickname;
    
    /** 头像 */
    private String avatar;
    
    /** 手机号(脱敏) */
    private String phone;
    
    /** 用户层级 */
    private Integer level;
    
    /** 层级描述 */
    private String levelDesc;
    
    /** 状态 */
    private Integer status;
    
    /** 状态描述 */
    private String statusDesc;
    
    /** 创建时间 */
    private LocalDateTime createTime;
    
    /**
     * 根据层级获取描述
     */
    public static String getLevelDesc(Integer level) {
        if (level == null) return "未知";
        return switch (level) {
            case 1 -> "1级-巡检员";
            case 2 -> "2级-班组长";
            case 3 -> "3级-车间主任";
            case 4 -> "4级-安全部门";
            case 5 -> "5级-厂级领导";
            default -> level + "级";
        };
    }
}
