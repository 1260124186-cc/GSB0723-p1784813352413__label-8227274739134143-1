package com.hazard.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 微信登录请求DTO
 */
@Data
public class WxLoginDTO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 微信登录code
     * 通过 wx.login() 获取
     */
    @NotBlank(message = "登录code不能为空")
    private String code;
    
    /**
     * 用户昵称(可选)
     */
    private String nickname;
    
    /**
     * 用户头像(可选)
     */
    private String avatar;
}
