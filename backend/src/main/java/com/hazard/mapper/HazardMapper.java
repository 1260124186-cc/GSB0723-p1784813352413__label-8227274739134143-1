package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hazard.entity.Hazard;
import com.hazard.vo.HazardVO;
import com.hazard.vo.ShutdownStatisticsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface HazardMapper extends BaseMapper<Hazard> {

    IPage<HazardVO> selectHazardPage(
            Page<HazardVO> page,
            @Param("status") Integer status,
            @Param("keyword") String keyword
    );

    HazardVO selectHazardDetail(@Param("hazardId") Long hazardId);

    IPage<HazardVO> selectUserHazards(
            Page<HazardVO> page,
            @Param("userId") Long userId,
            @Param("status") Integer status
    );

    List<HazardVO> selectHazardList(
            @Param("status") Integer status,
            @Param("keyword") String keyword
    );

    @Select("SELECT * FROM t_hazard WHERE hazard_no = #{hazardNo}")
    Hazard selectByHazardNo(@Param("hazardNo") String hazardNo);

    @Select("SELECT COUNT(*) FROM t_hazard WHERE current_level = #{level} AND status IN (0, 1)")
    Integer countPendingByLevel(@Param("level") Integer level);

    @Select("SELECT COUNT(*) FROM t_hazard WHERE reporter_id = #{userId}")
    Integer countByReporter(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM t_hazard WHERE assignee_id = #{userId} OR rectify_user_id = #{userId} OR review_user_id = #{userId} OR accept_user_id = #{userId}")
    Integer countByHandler(@Param("userId") Long userId);

    IPage<HazardVO> selectHazardPageExt(
            Page<HazardVO> page,
            @Param("status") Integer status,
            @Param("keyword") String keyword,
            @Param("windowNo") String windowNo,
            @Param("deviceCode") String deviceCode,
            @Param("areaLevel") Integer areaLevel,
            @Param("isFocusTrack") Integer isFocusTrack,
            @Param("isOverdue") Integer isOverdue,
            @Param("isHighRisk") Integer isHighRisk,
            @Param("recordType") Integer recordType,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate
    );

    List<HazardVO> selectHazardListExt(
            @Param("status") Integer status,
            @Param("keyword") String keyword,
            @Param("windowNo") String windowNo,
            @Param("deviceCode") String deviceCode,
            @Param("areaLevel") Integer areaLevel,
            @Param("isFocusTrack") Integer isFocusTrack,
            @Param("isOverdue") Integer isOverdue,
            @Param("isHighRisk") Integer isHighRisk,
            @Param("recordType") Integer recordType,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate
    );

    List<ShutdownStatisticsVO> selectShutdownStatistics(@Param("windowNo") String windowNo);

    HazardVO findExistingShutdownHazard(
            @Param("windowNo") String windowNo,
            @Param("deviceCode") String deviceCode,
            @Param("checkPoint") String checkPoint,
            @Param("shutdownCategory") Integer shutdownCategory,
            @Param("reportDate") String reportDate
    );

    List<HazardVO> selectHazardsByIds(@Param("ids") List<Long> ids);
}
