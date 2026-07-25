package com.hazard.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hazard.dto.WxLoginDTO;
import com.hazard.entity.User;
import com.hazard.vo.UserVO;

import java.util.Map;

/**
 * 用户服务接口
 */
public interface UserService {
    
    /**
     * 微信登录
     * 
     * @param dto 登录参数
     * @return 包含token和用户信息的Map
     */
    Map<String, Object> wxLogin(WxLoginDTO dto);
    
    /**
     * 根据ID获取用户
     * 
     * @param id 用户ID
     * @return 用户对象
     */
    User getById(Long id);
    
    /**
     * 获取用户VO
     * 
     * @param id 用户ID
     * @return 用户视图对象
     */
    UserVO getUserVO(Long id);
    
    /**
     * 更新用户信息
     * 
     * @param user 用户对象
     */
    void updateUser(User user);
    
    /**
     * 分页查询用户列表(管理后台用)
     * 
     * @param current 当前页
     * @param size 每页条数
     * @param nickname 昵称(模糊查询)
     * @param level 层级筛选
     * @param status 状态筛选
     * @return 分页结果
     */
    IPage<UserVO> pageUsers(Integer current, Integer size, String nickname, Integer level, Integer status);
    
    /**
     * 设置用户层级
     * 
     * @param userId 用户ID
     * @param level 新层级
     */
    void setUserLevel(Long userId, Integer level);
    
    /**
     * 设置用户状态
     * 
     * @param userId 用户ID
     * @param status 新状态
     */
    void setUserStatus(Long userId, Integer status);
}
