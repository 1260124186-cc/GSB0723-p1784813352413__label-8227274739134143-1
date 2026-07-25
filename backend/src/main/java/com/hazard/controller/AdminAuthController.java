package com.hazard.controller;

import com.hazard.common.Result;
import com.hazard.dto.AdminLoginDTO;
import com.hazard.entity.Admin;
import com.hazard.service.AdminService;
import com.hazard.util.UserContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 管理后台认证控制器
 * 处理管理员登录相关接口
 */
@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAuthController {
    
    private final AdminService adminService;
    
    /**
     * 管理员登录
     * 
     * @param dto 登录参数
     * @return token和管理员信息
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody AdminLoginDTO dto) {
        Map<String, Object> result = adminService.login(dto);
        return Result.success(result);
    }
    
    /**
     * 获取当前登录管理员信息
     * 
     * @return 管理员信息
     */
    @GetMapping("/info")
    public Result<Map<String, Object>> getInfo() {
        Long adminId = UserContext.getUserId();
        Admin admin = adminService.getById(adminId);
        
        Map<String, Object> result = new HashMap<>();
        result.put("id", admin.getId());
        result.put("username", admin.getUsername());
        result.put("name", admin.getName());
        
        return Result.success(result);
    }
    
    /**
     * 退出登录
     * 前端清除token即可,后端无需处理
     * 
     * @return 操作结果
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.success();
    }
}
