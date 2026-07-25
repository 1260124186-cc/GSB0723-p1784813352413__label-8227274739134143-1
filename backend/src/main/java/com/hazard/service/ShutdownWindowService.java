package com.hazard.service;

import com.hazard.common.PageResult;
import com.hazard.entity.ShutdownWindow;
import com.hazard.vo.ShutdownWindowVO;

import java.util.List;

/**
 * 停工窗口服务接口
 */
public interface ShutdownWindowService {

    /**
     * 创建停工窗口(系统按规则生成窗口编号)
     *
     * @param window 窗口信息(device_code/start_time/end_time/description)
     * @return 窗口ID
     */
    Long create(ShutdownWindow window);

    /**
     * 更新停工窗口(启停/信息)
     */
    void update(ShutdownWindow window);

    /**
     * 分页查询窗口列表(管理后台)
     */
    PageResult<ShutdownWindowVO> getPage(Integer page, Integer size, String deviceCode, Integer status);

    /**
     * 查询有效窗口列表(小程序选用，未结束的窗口)
     */
    List<ShutdownWindowVO> getActiveList();
}
