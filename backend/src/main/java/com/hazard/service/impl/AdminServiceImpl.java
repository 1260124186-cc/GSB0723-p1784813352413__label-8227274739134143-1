package com.hazard.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.hazard.common.BusinessException;
import com.hazard.common.Constants;
import com.hazard.common.ErrorCode;
import com.hazard.dto.AdminLoginDTO;
import com.hazard.entity.Admin;
import com.hazard.mapper.AdminMapper;
import com.hazard.service.AdminService;
import com.hazard.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 管理员服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {
    
    private final AdminMapper adminMapper;
    private final JwtUtil jwtUtil;
    
    @Override
    public Map<String, Object> login(AdminLoginDTO dto) {
        log.info("管理员登录, username: {}", dto.getUsername());
        
        // 查询管理员
        Admin admin = adminMapper.selectByUsername(dto.getUsername());
        if (admin == null) {
            throw BusinessException.of(ErrorCode.USERNAME_OR_PASSWORD_ERROR);
        }
        
        // 验证密码
        if (!BCrypt.checkpw(dto.getPassword(), admin.getPassword())) {
            throw BusinessException.of(ErrorCode.USERNAME_OR_PASSWORD_ERROR);
        }
        
        // 检查状态
        if (admin.getStatus() == Constants.UserStatus.DISABLED) {
            throw BusinessException.of(ErrorCode.ACCOUNT_DISABLED);
        }
        
        // 更新最后登录时间
        admin.setLastLoginTime(LocalDateTime.now());
        adminMapper.updateById(admin);
        
        // 生成Token
        String token = jwtUtil.generateToken(admin.getId(), Constants.UserType.ADMIN);
        
        // 返回结果(不返回密码)
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        
        Map<String, Object> adminInfo = new HashMap<>();
        adminInfo.put("id", admin.getId());
        adminInfo.put("username", admin.getUsername());
        adminInfo.put("name", admin.getName());
        result.put("admin", adminInfo);
        
        log.info("管理员登录成功, adminId: {}", admin.getId());
        return result;
    }
    
    @Override
    public Admin getById(Long id) {
        return adminMapper.selectById(id);
    }
}
