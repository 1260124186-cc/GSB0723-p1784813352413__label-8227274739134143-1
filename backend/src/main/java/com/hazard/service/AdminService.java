package com.hazard.service;

import com.hazard.dto.AdminLoginDTO;
import com.hazard.entity.Admin;

import java.util.Map;

/**
 * 管理员服务接口
 */
public interface AdminService {
    
    /**
     * 管理员登录
     * 
     * @param dto 登录参数
     * @return 包含token和管理员信息的Map
     */
    Map<String, Object> login(AdminLoginDTO dto);
    
    /**
     * 根据ID获取管理员
     * 
     * @param id 管理员ID
     * @return 管理员对象
     */
    Admin getById(Long id);
}
