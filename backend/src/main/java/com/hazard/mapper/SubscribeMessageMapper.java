package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.SubscribeMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订阅消息Mapper接口
 */
@Mapper
public interface SubscribeMessageMapper extends BaseMapper<SubscribeMessage> {
}
