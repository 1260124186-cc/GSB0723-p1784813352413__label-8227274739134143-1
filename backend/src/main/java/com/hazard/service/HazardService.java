package com.hazard.service;

import com.hazard.common.PageResult;
import com.hazard.dto.HazardSubmitDTO;
import com.hazard.dto.MergeDecisionDTO;
import com.hazard.dto.RectifyDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.dto.ReviewDTO;
import com.hazard.vo.*;

import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.List;

public interface HazardService {

    Long submit(HazardSubmitDTO dto);

    void push(Long hazardId);

    void assign(Long hazardId, Long assigneeId);

    void rectify(Long hazardId, RectifyDTO dto);

    void review(Long hazardId, ReviewDTO dto);

    void accept(Long hazardId, ReviewDTO dto);

    HazardVO getDetail(Long hazardId);

    PageResult<HazardVO> getPage(Integer page, Integer size, Integer status, String keyword);

    PageResult<HazardVO> getUserHazards(Long userId, Integer page, Integer size, Integer status);

    StatisticsVO getStatistics();

    void exportExcel(OutputStream outputStream, Integer status, String keyword);

    DashboardStatisticsVO getDashboardStatistics();

    void batchExportExcel(OutputStream outputStream, List<Long> hazardIds);

    void batchAssign(List<Long> hazardIds, Long assigneeId);

    void submitApproval(Long hazardId);

    void approve(Long hazardId, Boolean passed, String remark);

    List<ApprovalRecordVO> getApprovalRecords(Long hazardId);

    List<ShutdownWindowVO> getActiveShutdownWindows();

    List<ShutdownWindowVO> getAllShutdownWindows();

    ShutdownWindowVO createShutdownWindow(String deviceCode, LocalDateTime startTime, String description);

    void closeShutdownWindow(Long windowId);

    void recheck(Long hazardId, RecheckDTO dto);

    List<RecheckRecordVO> getRecheckRecords(Long hazardId);

    List<FollowUpVO> getFollowUps(Long hazardId);

    PageResult<HazardVO> getPageExt(Integer page, Integer size, Integer status, String keyword,
                                     String windowNo, String deviceCode, Integer areaLevel,
                                     Integer isFocusTrack, Integer isOverdue, Integer isHighRisk,
                                     Integer recordType, String startDate, String endDate);

    void exportExcelExt(OutputStream outputStream, Integer status, String keyword,
                        String windowNo, String deviceCode, Integer areaLevel,
                        Integer isFocusTrack, Integer isOverdue, Integer isHighRisk,
                        Integer recordType, String startDate, String endDate);

    List<ShutdownStatisticsVO> getShutdownStatistics(String windowNo);

    void refreshOverdueStatus();

    void addFollowUp(Long mainHazardId, Long reporterId, String supplementaryDesc, List<String> imageUrls);

    /**
     * 处理合并判断请求（值班长操作）
     */
    void handleMergeDecision(MergeDecisionDTO dto);

    /**
     * 获取待合并判断列表
     */
    List<MergeRequestVO> getPendingMergeRequests(String windowNo);

    /**
     * 构建完整时间线
     */
    List<TimelineEventVO> buildTimeline(Long hazardId);
}
