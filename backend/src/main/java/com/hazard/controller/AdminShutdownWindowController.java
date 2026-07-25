package com.hazard.controller;

import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.entity.ShutdownWindow;
import com.hazard.service.ShutdownWindowService;
import com.hazard.vo.ShutdownWindowVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 管理后台停工窗口管理控制器
 * 处理停工窗口的创建、列表、启停等接口
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/shutdown-window")
@RequiredArgsConstructor
public class AdminShutdownWindowController {

    private final ShutdownWindowService shutdownWindowService;

    /**
     * 创建停工窗口(系统自动生成窗口编号)
     *
     * @param window 窗口信息(deviceCode/startTime/endTime/description)
     * @return 窗口ID
     */
    @PostMapping("/create")
    public Result<Long> create(@RequestBody ShutdownWindow window) {
        Long id = shutdownWindowService.create(window);
        return Result.success(id);
    }

    /**
     * 更新停工窗口(启停/信息)
     *
     * @param id 窗口ID
     * @param window 窗口信息
     * @return 操作结果
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody ShutdownWindow window) {
        window.setId(id);
        shutdownWindowService.update(window);
        return Result.success();
    }

    /**
     * 分页查询停工窗口列表
     *
     * @param current 当前页
     * @param size 每页条数
     * @param deviceCode 装置简称筛选
     * @param status 状态筛选
     * @return 分页结果
     */
    @GetMapping("/list")
    public Result<PageResult<ShutdownWindowVO>> list(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String deviceCode,
            @RequestParam(required = false) Integer status) {
        return Result.success(shutdownWindowService.getPage(current, size, deviceCode, status));
    }

    /**
     * 获取有效窗口列表(下拉选用)
     *
     * @return 窗口列表
     */
    @GetMapping("/active")
    public Result<java.util.List<ShutdownWindowVO>> active() {
        return Result.success(shutdownWindowService.getActiveList());
    }
}
