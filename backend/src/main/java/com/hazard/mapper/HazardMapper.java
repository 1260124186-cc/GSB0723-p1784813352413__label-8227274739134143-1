package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.entity.Hazard;
import com.hazard.vo.HazardVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 隐患数据访问层
 * 提供隐患相关的数据库操作
 *
 * @author hazard-inspection
 * @version 1.0.0
 */
@Mapper
public interface HazardMapper extends BaseMapper<Hazard> {

    /**
     * 分页查询隐患列表（带关联信息）
     *
     * @param page 分页参数
     * @param status 状态筛选（可选）
     * @param keyword 关键词搜索（可选）
     * @return 分页结果
     */
    IPage<HazardVO> selectHazardPage(
            Page<HazardVO> page,
            @Param("status") Integer status,
            @Param("keyword") String keyword
    );

    /**
     * 分页查询隐患列表（带停工窗口筛选条件）
     * 仅返回主记录(is_follow=0)
     */
    IPage<HazardVO> selectHazardPageByQuery(
            Page<HazardVO> page,
            @Param("q") HazardQueryDTO query
    );

    /**
     * 查询隐患列表（不分页，带停工窗口筛选条件，用于导出）
     * 仅返回主记录(is_follow=0)
     */
    List<HazardVO> selectHazardListByQuery(@Param("q") HazardQueryDTO query);

    /**
     * 查询隐患详情（带所有关联信息）
     *
     * @param hazardId 隐患ID
     * @return 隐患详情VO
     */
    HazardVO selectHazardDetail(@Param("hazardId") Long hazardId);

    /**
     * 查询主记录的跟进列表(基础字段，不含图片)
     *
     * @param parentId 主记录ID
     * @return 跟进记录列表
     */
    List<HazardVO> selectFollowList(@Param("parentId") Long parentId);

    /**
     * 查询用户相关的隐患列表
     * 包括：用户上报的、用户处理的、用户所在层级的
     *
     * @param page 分页参数
     * @param userId 用户ID
     * @param status 状态筛选（可选）
     * @return 分页结果
     */
    IPage<HazardVO> selectUserHazards(
            Page<HazardVO> page,
            @Param("userId") Long userId,
            @Param("status") Integer status
    );

    /**
     * 查询隐患列表（不分页，用于导出）
     *
     * @param status 状态筛选（可选）
     * @param keyword 关键词搜索（可选）
     * @return 隐患列表
     */
    List<HazardVO> selectHazardList(
            @Param("status") Integer status,
            @Param("keyword") String keyword
    );

    /**
     * 根据隐患编号查询
     *
     * @param hazardNo 隐患编号
     * @return 隐患实体
     */
    @Select("SELECT * FROM t_hazard WHERE hazard_no = #{hazardNo}")
    Hazard selectByHazardNo(@Param("hazardNo") String hazardNo);

    /**
     * 统计指定层级待处理的隐患数量
     *
     * @param level 层级
     * @return 数量
     */
    @Select("SELECT COUNT(*) FROM t_hazard WHERE current_level = #{level} AND status IN (0, 1)")
    Integer countPendingByLevel(@Param("level") Integer level);

    /**
     * 统计用户上报的隐患数量
     *
     * @param userId 用户ID
     * @return 数量
     */
    @Select("SELECT COUNT(*) FROM t_hazard WHERE reporter_id = #{userId}")
    Integer countByReporter(@Param("userId") Long userId);

    /**
     * 统计用户处理的隐患数量
     *
     * @param userId 用户ID
     * @return 数量
     */
    @Select("SELECT COUNT(*) FROM t_hazard WHERE assignee_id = #{userId} OR rectify_user_id = #{userId} OR review_user_id = #{userId} OR accept_user_id = #{userId}")
    Integer countByHandler(@Param("userId") Long userId);
}
