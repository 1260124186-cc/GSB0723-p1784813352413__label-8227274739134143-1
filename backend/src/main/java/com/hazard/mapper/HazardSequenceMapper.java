package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.HazardSequence;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 隐患编号序列Mapper接口
 */
@Mapper
public interface HazardSequenceMapper extends BaseMapper<HazardSequence> {
    
    /**
     * 根据日期键查询序列
     * 
     * @param dateKey 日期键
     * @return 序列对象
     */
    @Select("SELECT * FROM t_hazard_sequence WHERE date_key = #{dateKey} FOR UPDATE")
    HazardSequence selectByDateKeyForUpdate(@Param("dateKey") String dateKey);
    
    /**
     * 递增序号
     * 
     * @param dateKey 日期键
     * @return 影响行数
     */
    @Update("UPDATE t_hazard_sequence SET current_seq = current_seq + 1 WHERE date_key = #{dateKey}")
    int incrementSeq(@Param("dateKey") String dateKey);
}
