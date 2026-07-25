package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.HazardRegulation;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 隐患-法规关联Mapper接口
 */
@Mapper
public interface HazardRegulationMapper extends BaseMapper<HazardRegulation> {
    
    /**
     * 根据隐患ID删除关联
     * 
     * @param hazardId 隐患ID
     * @return 影响行数
     */
    @Delete("DELETE FROM t_hazard_regulation WHERE hazard_id = #{hazardId}")
    int deleteByHazardId(@Param("hazardId") Long hazardId);
}
