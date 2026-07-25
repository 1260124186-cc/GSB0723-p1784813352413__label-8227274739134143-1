package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.HazardImage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 隐患图片Mapper接口
 */
@Mapper
public interface HazardImageMapper extends BaseMapper<HazardImage> {
    
    /**
     * 根据隐患ID查询图片列表
     * 
     * @param hazardId 隐患ID
     * @return 图片列表
     */
    @Select("SELECT * FROM t_hazard_image WHERE hazard_id = #{hazardId} ORDER BY type, create_time")
    List<HazardImage> selectByHazardId(@Param("hazardId") Long hazardId);
    
    /**
     * 根据隐患ID和类型查询图片列表
     * 
     * @param hazardId 隐患ID
     * @param type 图片类型(1上报 2整改)
     * @return 图片列表
     */
    @Select("SELECT * FROM t_hazard_image WHERE hazard_id = #{hazardId} AND type = #{type} ORDER BY create_time")
    List<HazardImage> selectByHazardIdAndType(@Param("hazardId") Long hazardId, @Param("type") Integer type);
}
