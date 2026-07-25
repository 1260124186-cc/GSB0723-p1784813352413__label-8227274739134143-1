package com.hazard.controller;

import com.hazard.common.Result;
import com.hazard.dto.WxLoginDTO;
import com.hazard.entity.User;
import com.hazard.service.UserService;
import com.hazard.util.UserContext;
import com.hazard.vo.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 微信小程序认证控制器
 * 处理微信登录和用户信息相关接口
 */
@Slf4j
@RestController
@RequestMapping("/api/wx")
@RequiredArgsConstructor
public class WxAuthController {
    
    private final UserService userService;
    
    /**
     * 微信登录
     * 通过小程序获取的code换取token
     * 
     * @param dto 登录参数(包含code)
     * @return token和用户信息
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody WxLoginDTO dto) {
        Map<String, Object> result = userService.wxLogin(dto);
        return Result.success(result);
    }
    
    /**
     * 获取当前登录用户信息
     * 
     * @return 用户信息
     */
    @GetMapping("/user/info")
    public Result<UserVO> getUserInfo() {
        Long userId = UserContext.getUserId();
        UserVO vo = userService.getUserVO(userId);
        return Result.success(vo);
    }
    
    /**
     * 更新用户信息
     * 
     * @param user 用户信息(昵称、头像等)
     * @return 操作结果
     */
    @PutMapping("/user/info")
    public Result<Void> updateUserInfo(@RequestBody User user) {
        Long userId = UserContext.getUserId();
        user.setId(userId);
        // 只允许更新昵称和头像
        User updateUser = new User();
        updateUser.setId(userId);
        updateUser.setNickname(user.getNickname());
        updateUser.setAvatar(user.getAvatar());
        userService.updateUser(updateUser);
        return Result.success();
    }
}
