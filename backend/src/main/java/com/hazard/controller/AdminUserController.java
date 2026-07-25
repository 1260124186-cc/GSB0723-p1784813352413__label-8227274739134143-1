package com.hazard.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.service.UserService;
import com.hazard.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 管理后台用户管理控制器
 * 处理用户列表、层级设置、状态管理等接口
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/user")
@RequiredArgsConstructor
public class AdminUserController {
    
    private final UserService userService;
    
    /**
     * 分页查询用户列表
     * 
     * @param current 当前页
     * @param size 每页条数
     * @param nickname 昵称(模糊查询)
     * @param level 层级筛选
     * @param status 状态筛选
     * @return 分页结果
     */
    @GetMapping("/list")
    public Result<PageResult<UserVO>> list(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String nickname,
            @RequestParam(required = false) Integer level,
            @RequestParam(required = false) Integer status) {
        IPage<UserVO> page = userService.pageUsers(current, size, nickname, level, status);
        return Result.success(PageResult.of(page));
    }
    
    /**
     * 设置用户层级
     * 
     * @param id 用户ID
     * @param level 新层级(1-5)
     * @return 操作结果
     */
    @PutMapping("/level/{id}")
    public Result<Void> setLevel(@PathVariable Long id, @RequestParam Integer level) {
        userService.setUserLevel(id, level);
        return Result.success();
    }
    
    /**
     * 设置用户状态
     * 
     * @param id 用户ID
     * @param status 新状态(0禁用 1启用)
     * @return 操作结果
     */
    @PutMapping("/status/{id}")
    public Result<Void> setStatus(@PathVariable Long id, @RequestParam Integer status) {
        userService.setUserStatus(id, status);
        return Result.success();
    }
}
