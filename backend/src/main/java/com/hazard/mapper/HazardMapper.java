package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.entity.Hazard;
import com.hazard.vo.HazardVO;
import com.hazard.vo.ShutdownStatisticsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 隐患数据访问层
 */
@Mapper
public interface HazardMapper extends BaseMapper<Hazard> {

    /**
     * 分页查询隐患列表(支持停工窗口筛选)
     */
    IPage<HazardVO> selectHazardPage(Page<HazardVO> page, @Param("q") HazardQueryDTO q);

    /**
     * 查询隐患详情(带所有关联信息)
     */
    HazardVO selectHazardDetail(@Param("hazardId") Long hazardId);

    /**
     * 查询用户相关的隐患列表
     */
    IPage<HazardVO> selectUserHazards(
            Page<HazardVO> page,
            @Param("userId") Long userId,
            @Param("status") Integer status
    );

    /**
     * 查询隐患列表(不分页, 用于导出, 支持停工窗口筛选)
     */
    List<HazardVO> selectHazardList(@Param("q") HazardQueryDTO q);

    /**
     * 根据隐患编号查询
     */
    @Select("SELECT * FROM t_hazard WHERE hazard_no = #{hazardNo}")
    Hazard selectByHazardNo(@Param("hazardNo") String hazardNo);

    /**
     * 统计指定层级待处理的隐患数量
     */
    @Select("SELECT COUNT(*) FROM t_hazard WHERE current_level = #{level} AND status IN (0, 1)")
    Integer countPendingByLevel(@Param("level") Integer level);

    /**
     * 统计用户上报的隐患数量
     */
    @Select("SELECT COUNT(*) FROM t_hazard WHERE reporter_id = #{userId}")
    Integer countByReporter(@Param("userId") Long userId);

    /**
     * 统计用户处理的隐患数量
     */
    @Select("SELECT COUNT(*) FROM t_hazard WHERE assignee_id = #{userId} OR rectify_user_id = #{userId} OR review_user_id = #{userId} OR accept_user_id = #{userId}")
    Integer countByHandler(@Param("userId") Long userId);

    // ==================== 停工窗口扩展 ====================

    /**
     * 查找可合并的主记录(同窗口/同日期/同装置/同点位/同分类, 且未闭环)
     * 按创建时间倒序取最近一条
     */
    @Select("SELECT * FROM t_hazard " +
            "WHERE merge_key = #{mergeKey} " +
            "AND parent_hazard_id = 0 " +
            "AND shutdown_flag = 1 " +
            "AND status <> 5 " +
            "AND DATE(create_time) = #{dateKey} " +
            "ORDER BY create_time DESC LIMIT 1")
    Hazard findMergeCandidate(@Param("mergeKey") String mergeKey, @Param("dateKey") String dateKey);

    /**
     * 停工窗口维度统计
     */
    ShutdownStatisticsVO selectShutdownStatistics(@Param("windowNo") String windowNo);

    /**
     * 按停工分类统计
     */
    List<ShutdownStatisticsVO.CategoryCount> selectShutdownByCategory(@Param("windowNo") String windowNo);

    /**
     * 按区域等级统计
     */
    List<ShutdownStatisticsVO.CategoryCount> selectShutdownByAreaLevel(@Param("windowNo") String windowNo);

    /**
     * 按装置统计
     */
    List<ShutdownStatisticsVO.CategoryCount> selectShutdownByDevice(@Param("windowNo") String windowNo);
}
