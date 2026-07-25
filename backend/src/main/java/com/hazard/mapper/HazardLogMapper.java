package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.HazardLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 隐患操作日志Mapper接口
 */
@Mapper
public interface HazardLogMapper extends BaseMapper<HazardLog> {
    
    /**
     * 根据隐患ID查询操作日志
     * 
     * @param hazardId 隐患ID
     * @return 日志列表
     */
    @Select("SELECT * FROM t_hazard_log WHERE hazard_id = #{hazardId} ORDER BY create_time")
    List<HazardLog> selectByHazardId(@Param("hazardId") Long hazardId);
}
