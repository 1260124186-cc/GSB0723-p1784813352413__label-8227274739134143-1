package com.hazard.service;

import com.hazard.common.PageResult;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.dto.HazardSubmitDTO;
import com.hazard.dto.RectifyDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.dto.ReviewDTO;
import com.hazard.vo.ApprovalRecordVO;
import com.hazard.vo.DashboardStatisticsVO;
import com.hazard.vo.HazardVO;
import com.hazard.vo.ShutdownStatisticsVO;
import com.hazard.vo.StatisticsVO;

import java.io.OutputStream;
import java.util.List;

/**
 * 隐患服务接口
 */
public interface HazardService {

    /**
     * 提交隐患(支持停工窗口自动合并跟进)
     * @return 主记录ID(合并时返回被挂接的主记录ID)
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
     * 提交整改(停工窗口支持整改前/后对比图, 高风险进入待复核)
     */
    void rectify(Long hazardId, RectifyDTO dto);

    /**
     * 复查(普通隐患/停工非高风险)
     */
    void review(Long hazardId, ReviewDTO dto);

    /**
     * 验收
     */
    void accept(Long hazardId, ReviewDTO dto);

    /**
     * 停工窗口高风险复核
     */
    void recheck(Long hazardId, RecheckDTO dto);

    /**
     * 获取隐患详情(含跟进列表/时间线/整改前后图)
     */
    HazardVO getDetail(Long hazardId);

    /**
     * 分页查询(支持停工窗口筛选)
     */
    PageResult<HazardVO> getPage(HazardQueryDTO q);

    /**
     * 兼容旧签名的分页查询
     */
    PageResult<HazardVO> getPage(Integer page, Integer size, Integer status, String keyword);

    /**
     * 查询用户相关隐患
     */
    PageResult<HazardVO> getUserHazards(Long userId, Integer page, Integer size, Integer status);

    /**
     * 获取统计数据(常规)
     */
    StatisticsVO getStatistics();

    /**
     * 获取停工窗口维度统计
     * @param windowNo 为空时汇总全部停工窗口
     */
    ShutdownStatisticsVO getShutdownStatistics(String windowNo);

    /**
     * 导出Excel(支持停工窗口筛选)
     */
    void exportExcel(OutputStream outputStream, HazardQueryDTO q);

    /**
     * 兼容旧签名导出
     */
    void exportExcel(OutputStream outputStream, Integer status, String keyword);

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
