package com.hazard.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.entity.OperationLog;
import com.hazard.mapper.OperationLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

/**
 * 管理后台操作日志控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/log")
@RequiredArgsConstructor
public class AdminLogController {
    
    private final OperationLogMapper operationLogMapper;
    
    /**
     * 分页查询操作日志
     * 
     * @param current 当前页
     * @param size 每页条数
     * @param module 模块筛选
     * @param action 操作类型筛选
     * @return 分页结果
     */
    @GetMapping("/list")
    public Result<PageResult<OperationLog>> list(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action) {
        
        Page<OperationLog> page = new Page<>(current, size);
        
        LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(module)) {
            wrapper.eq(OperationLog::getModule, module);
        }
        if (StringUtils.hasText(action)) {
            wrapper.eq(OperationLog::getAction, action);
        }
        wrapper.orderByDesc(OperationLog::getCreateTime);
        
        IPage<OperationLog> result = operationLogMapper.selectPage(page, wrapper);
        return Result.success(PageResult.of(result));
    }
}
