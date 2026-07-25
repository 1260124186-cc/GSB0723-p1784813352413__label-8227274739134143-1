package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.HazardMergeRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface HazardMergeRequestMapper extends BaseMapper<HazardMergeRequest> {

    @Select("SELECT * FROM t_hazard_merge_request WHERE status = 0 ORDER BY create_time DESC")
    List<HazardMergeRequest> selectAllPending();

    @Select("SELECT * FROM t_hazard_merge_request WHERE status = 0 AND window_no = #{windowNo} ORDER BY create_time DESC")
    List<HazardMergeRequest> selectPendingByWindow(@Param("windowNo") String windowNo);

    @Select("SELECT * FROM t_hazard_merge_request WHERE new_hazard_id = #{newHazardId} LIMIT 1")
    HazardMergeRequest selectByNewHazardId(@Param("newHazardId") Long newHazardId);

    @Select("SELECT * FROM t_hazard_merge_request WHERE target_main_hazard_id = #{mainHazardId} ORDER BY create_time ASC")
    List<HazardMergeRequest> selectByMainHazardId(@Param("mainHazardId") Long mainHazardId);
}
