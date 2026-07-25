package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.ShutdownWindow;
import org.apache.ibatis.annotations.Mapper;

/**
 * 停工窗口Mapper接口
 */
@Mapper
public interface ShutdownWindowMapper extends BaseMapper<ShutdownWindow> {
}
