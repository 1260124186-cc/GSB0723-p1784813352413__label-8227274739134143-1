package com.hazard.controller;

import com.hazard.common.Result;
import com.hazard.entity.User;
import com.hazard.mapper.UserMapper;
import com.hazard.util.UserContext;
import com.hazard.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 微信小程序用户控制器
 * 提供用户查询接口
 */
@Slf4j
@RestController
@RequestMapping("/api/wx/user")
@RequiredArgsConstructor
public class WxUserController {
    
    private final UserMapper userMapper;
    
    /**
     * 获取指定层级的用户列表
     * 用于指派整改人时选择
     * 
     * @param level 用户层级
     * @return 用户列表
     */
    @GetMapping("/list-by-level")
    public Result<List<UserVO>> listByLevel(@RequestParam Integer level) {
        List<User> users = userMapper.selectByLevel(level);
        List<UserVO> voList = users.stream().map(user -> {
            UserVO vo = new UserVO();
            vo.setId(user.getId());
            vo.setNickname(user.getNickname());
            vo.setAvatar(user.getAvatar());
            vo.setLevel(user.getLevel());
            vo.setLevelDesc(UserVO.getLevelDesc(user.getLevel()));
            return vo;
        }).collect(Collectors.toList());
        return Result.success(voList);
    }
}
