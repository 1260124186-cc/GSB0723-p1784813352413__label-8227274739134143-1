package com.hazard.service;

import com.hazard.common.PageResult;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.dto.HazardSubmitDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.dto.RectifyDTO;
import com.hazard.dto.ReviewDTO;
import com.hazard.vo.ApprovalRecordVO;
import com.hazard.vo.DashboardStatisticsVO;
import com.hazard.vo.HazardVO;
import com.hazard.vo.StatisticsVO;

import java.io.OutputStream;
import java.util.List;

/**
 * 隐患服务接口
 */
public interface HazardService {

    /**
     * 提交隐患
     */
    Long submit(HazardSubmitDTO dto);

    /**
     * 推送隐患
     */
    void push(Long hazardId);

    /**
     * 指派整改人
     */
    void assign(Long hazardId, Long assigneeId);

    /**
     * 提交整改
     */
    void rectify(Long hazardId, RectifyDTO dto);

    /**
     * 复查
     */
    void review(Long hazardId, ReviewDTO dto);

    /**
     * 复核(停工窗口高风险隐患整改后，替代复查)
     */
    void recheck(Long hazardId, RecheckDTO dto);

    /**
     * 验收
     */
    void accept(Long hazardId, ReviewDTO dto);

    /**
     * 获取隐患详情
     */
    HazardVO getDetail(Long hazardId);

    /**
     * 分页查询
     */
    PageResult<HazardVO> getPage(Integer page, Integer size, Integer status, String keyword);

    /**
     * 分页查询(带停工窗口筛选)
     */
    PageResult<HazardVO> getPageByQuery(Integer page, Integer size, HazardQueryDTO query);

    /**
     * 查询用户相关隐患
     */
    PageResult<HazardVO> getUserHazards(Long userId, Integer page, Integer size, Integer status);

    /**
     * 获取统计数据
     */
    StatisticsVO getStatistics();

    /**
     * 导出Excel
     */
    void exportExcel(OutputStream outputStream, Integer status, String keyword);

    /**
     * 导出Excel(带停工窗口筛选)
     */
    void exportExcelByQuery(OutputStream outputStream, HazardQueryDTO query);

    // ==================== 新增方法 ====================

    /**
     * 获取数据统计大屏数据
     */
    DashboardStatisticsVO getDashboardStatistics();

    /**
     * 批量导出Excel
     */
    void batchExportExcel(OutputStream outputStream, List<Long> hazardIds);

    /**
     * 批量指派整改人
     */
    void batchAssign(List<Long> hazardIds, Long assigneeId);

    /**
     * 提交审批
     */
    void submitApproval(Long hazardId);

    /**
     * 审批
     */
    void approve(Long hazardId, Boolean passed, String remark);

    /**
     * 获取审批记录
     */
    List<ApprovalRecordVO> getApprovalRecords(Long hazardId);
}
