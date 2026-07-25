package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.HazardType;
import org.apache.ibatis.annotations.Mapper;

/**
 * 隐患类型配置Mapper接口
 */
@Mapper
public interface HazardTypeMapper extends BaseMapper<HazardType> {
}
