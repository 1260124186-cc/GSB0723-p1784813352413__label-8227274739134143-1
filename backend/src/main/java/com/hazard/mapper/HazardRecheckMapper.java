package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.HazardRecheck;
import org.apache.ibatis.annotations.Mapper;

/**
 * 隐患复核记录Mapper接口
 */
@Mapper
public interface HazardRecheckMapper extends BaseMapper<HazardRecheck> {
}
