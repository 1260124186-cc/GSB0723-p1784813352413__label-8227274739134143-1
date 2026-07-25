package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.HazardFollowup;
import com.hazard.vo.FollowupVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 停工窗口跟进记录数据访问层
 */
@Mapper
public interface HazardFollowupMapper extends BaseMapper<HazardFollowup> {

    /**
     * 查询主隐患下的所有跟进记录(含上报人姓名)
     */
    @Select("SELECT f.id, f.hazard_id AS hazardId, f.window_no AS windowNo, " +
            "f.reporter_id AS reporterId, u.nickname AS reporterName, " +
            "f.report_time AS reportTime, f.supplement_desc AS supplementDesc, f.image_urls AS imageUrls " +
            "FROM t_hazard_followup f " +
            "LEFT JOIN t_user u ON f.reporter_id = u.id " +
            "WHERE f.hazard_id = #{hazardId} " +
            "ORDER BY f.report_time ASC")
    List<FollowupVO> selectFollowupsByHazardId(@Param("hazardId") Long hazardId);
}
