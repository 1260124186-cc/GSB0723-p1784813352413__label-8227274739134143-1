package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.Regulation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 法规Mapper接口
 */
@Mapper
public interface RegulationMapper extends BaseMapper<Regulation> {
    
    /**
     * 根据分类查询法规列表
     * 
     * @param category 分类
     * @return 法规列表
     */
    @Select("SELECT * FROM t_regulation WHERE category = #{category} AND status = 1 ORDER BY sort_order")
    List<Regulation> selectByCategory(@Param("category") String category);
    
    /**
     * 查询所有启用的法规
     * 
     * @return 法规列表
     */
    @Select("SELECT * FROM t_regulation WHERE status = 1 ORDER BY category, sort_order")
    List<Regulation> selectAllEnabled();
    
    /**
     * 根据隐患ID查询关联的法规
     * 
     * @param hazardId 隐患ID
     * @return 法规列表
     */
    @Select("SELECT r.* FROM t_regulation r " +
            "INNER JOIN t_hazard_regulation hr ON r.id = hr.regulation_id " +
            "WHERE hr.hazard_id = #{hazardId}")
    List<Regulation> selectByHazardId(@Param("hazardId") Long hazardId);
}
