package com.hazard.service.impl;

import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hazard.common.BusinessException;
import com.hazard.common.Constants;
import com.hazard.dto.WxLoginDTO;
import com.hazard.entity.User;
import com.hazard.mapper.UserMapper;
import com.hazard.service.UserService;
import com.hazard.util.JwtUtil;
import com.hazard.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    
    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    
    @Value("${wechat.app-id}")
    private String appId;
    
    @Value("${wechat.app-secret}")
    private String appSecret;
    
    @Value("${wechat.mock-enabled:true}")
    private boolean mockEnabled;
    
    /**
     * 微信登录
     * 1. 通过code换取openid（Mock模式直接使用code作为openid）
     * 2. 根据openid查询或创建用户
     * 3. 生成JWT Token
     */
    @Override
    @Transactional
    public Map<String, Object> wxLogin(WxLoginDTO dto) {
        log.info("微信登录, code: {}, mockEnabled: {}", dto.getCode(), mockEnabled);
        
        // 获取openid（Mock模式或真实模式）
        String openid;
        if (mockEnabled) {
            // Mock模式：直接使用code生成openid，方便测试
            openid = "mock_openid_" + dto.getCode();
            log.info("Mock模式登录, 生成openid: {}", openid);
        } else {
            // 真实模式：调用微信接口获取openid
            openid = getOpenidByCode(dto.getCode());
        }
        
        // 查询用户是否存在
        User user = userMapper.selectByOpenid(openid);
        
        if (user == null) {
            // 新用户,创建账号
            user = new User();
            user.setOpenid(openid);
            user.setNickname(StringUtils.hasText(dto.getNickname()) ? dto.getNickname() : "用户" + openid.substring(openid.length() - 6));
            user.setAvatar(dto.getAvatar());
            user.setLevel(Constants.UserLevel.LEVEL_1);  // 默认1级
            user.setStatus(Constants.UserStatus.ENABLED);
            userMapper.insert(user);
            log.info("新用户注册成功, userId: {}, openid: {}", user.getId(), openid);
        } else {
            // 老用户,更新信息
            if (StringUtils.hasText(dto.getNickname())) {
                user.setNickname(dto.getNickname());
            }
            if (StringUtils.hasText(dto.getAvatar())) {
                user.setAvatar(dto.getAvatar());
            }
            userMapper.updateById(user);
        }
        
        // 检查用户状态
        if (user.getStatus() == Constants.UserStatus.DISABLED) {
            throw new BusinessException("账号已被禁用,请联系管理员");
        }
        
        // 生成Token
        String token = jwtUtil.generateToken(user.getId(), Constants.UserType.WX_USER);
        
        // 返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("user", convertToVO(user));
        
        return result;
    }
    
    /**
     * 通过code换取openid
     */
    private String getOpenidByCode(String code) {
        // 构建请求URL
        String url = String.format(
                "https://api.weixin.qq.com/sns/jscode2session?appid=%s&secret=%s&js_code=%s&grant_type=authorization_code",
                appId, appSecret, code
        );
        
        try {
            // 发送请求
            String response = HttpUtil.get(url, 5000);
            log.debug("微信登录响应: {}", response);
            
            JSONObject json = JSONUtil.parseObj(response);
            
            // 检查错误
            if (json.containsKey("errcode") && json.getInt("errcode") != 0) {
                log.error("微信登录失败: {}", response);
                throw new BusinessException("微信登录失败: " + json.getStr("errmsg"));
            }
            
            String openid = json.getStr("openid");
            if (!StringUtils.hasText(openid)) {
                throw new BusinessException("获取openid失败");
            }
            
            return openid;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用微信接口异常", e);
            throw new BusinessException("微信登录失败,请重试");
        }
    }
    
    @Override
    public User getById(Long id) {
        return userMapper.selectById(id);
    }
    
    @Override
    public UserVO getUserVO(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            return null;
        }
        return convertToVO(user);
    }
    
    @Override
    public void updateUser(User user) {
        userMapper.updateById(user);
    }
    
    @Override
    public IPage<UserVO> pageUsers(Integer current, Integer size, String nickname, Integer level, Integer status) {
        Page<User> page = new Page<>(current, size);
        
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(nickname)) {
            wrapper.like(User::getNickname, nickname);
        }
        if (level != null) {
            wrapper.eq(User::getLevel, level);
        }
        if (status != null) {
            wrapper.eq(User::getStatus, status);
        }
        wrapper.orderByDesc(User::getCreateTime);
        
        IPage<User> userPage = userMapper.selectPage(page, wrapper);
        
        // 转换为VO
        return userPage.convert(this::convertToVO);
    }
    
    @Override
    @Transactional
    public void setUserLevel(Long userId, Integer level) {
        if (level < Constants.UserLevel.LEVEL_1 || level > Constants.UserLevel.MAX_LEVEL) {
            throw new BusinessException("无效的用户层级");
        }
        
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        
        user.setLevel(level);
        userMapper.updateById(user);
        log.info("设置用户层级, userId: {}, level: {}", userId, level);
    }
    
    @Override
    @Transactional
    public void setUserStatus(Long userId, Integer status) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        
        user.setStatus(status);
        userMapper.updateById(user);
        log.info("设置用户状态, userId: {}, status: {}", userId, status);
    }
    
    /**
     * 将User转换为UserVO
     */
    private UserVO convertToVO(User user) {
        UserVO vo = new UserVO();
        BeanUtils.copyProperties(user, vo);
        vo.setLevelDesc(UserVO.getLevelDesc(user.getLevel()));
        vo.setStatusDesc(user.getStatus() == Constants.UserStatus.ENABLED ? "正常" : "禁用");
        // 手机号脱敏
        if (StringUtils.hasText(user.getPhone()) && user.getPhone().length() == 11) {
            vo.setPhone(user.getPhone().substring(0, 3) + "****" + user.getPhone().substring(7));
        }
        return vo;
    }
}
