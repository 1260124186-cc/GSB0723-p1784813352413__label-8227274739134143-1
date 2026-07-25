package com.hazard.controller;

import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.dto.MergeDecisionDTO;
import com.hazard.service.HazardService;
import com.hazard.vo.*;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/hazard")
@RequiredArgsConstructor
public class AdminHazardController {

    private final HazardService hazardService;

    @GetMapping("/list")
    public Result<PageResult<HazardVO>> list(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String windowNo,
            @RequestParam(required = false) String deviceCode,
            @RequestParam(required = false) Integer areaLevel,
            @RequestParam(required = false) Integer isFocusTrack,
            @RequestParam(required = false) Integer isOverdue,
            @RequestParam(required = false) Integer isHighRisk,
            @RequestParam(required = false) Integer recordType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        PageResult<HazardVO> page = hazardService.getPageExt(current, size, status, keyword,
                windowNo, deviceCode, areaLevel, isFocusTrack, isOverdue, isHighRisk, recordType, startDate, endDate);
        return Result.success(page);
    }

    @GetMapping("/detail/{id}")
    public Result<HazardVO> detail(@PathVariable Long id) {
        HazardVO vo = hazardService.getDetail(id);
        return Result.success(vo);
    }

    @GetMapping("/export")
    public void export(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String windowNo,
            @RequestParam(required = false) String deviceCode,
            @RequestParam(required = false) Integer areaLevel,
            @RequestParam(required = false) Integer isFocusTrack,
            @RequestParam(required = false) Integer isOverdue,
            @RequestParam(required = false) Integer isHighRisk,
            @RequestParam(required = false) Integer recordType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            HttpServletResponse response) {

        try {
            String filename = "隐患数据_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(filename, StandardCharsets.UTF_8));

            hazardService.exportExcelExt(response.getOutputStream(), status, keyword,
                    windowNo, deviceCode, areaLevel, isFocusTrack, isOverdue, isHighRisk, recordType, startDate, endDate);

        } catch (IOException e) {
            log.error("导出Excel失败", e);
        }
    }

    @GetMapping("/statistics")
    public Result<StatisticsVO> statistics() {
        StatisticsVO vo = hazardService.getStatistics();
        return Result.success(vo);
    }

    @GetMapping("/dashboard")
    public Result<DashboardStatisticsVO> dashboard() {
        DashboardStatisticsVO vo = hazardService.getDashboardStatistics();
        return Result.success(vo);
    }

    @PostMapping("/batch-export")
    public void batchExport(
            @RequestBody Map<String, List<Long>> requestBody,
            HttpServletResponse response) {

        List<Long> hazardIds = requestBody.get("hazardIds");
        if (hazardIds == null || hazardIds.isEmpty()) {
            throw new IllegalArgumentException("请选择要导出的隐患");
        }

        try {
            String filename = "隐患数据_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(filename, StandardCharsets.UTF_8));

            hazardService.batchExportExcel(response.getOutputStream(), hazardIds);

        } catch (IOException e) {
            log.error("批量导出Excel失败", e);
        }
    }

    @PostMapping("/batch-assign")
    public Result<Void> batchAssign(@RequestBody Map<String, Object> requestBody) {
        @SuppressWarnings("unchecked")
        List<Long> hazardIds = (List<Long>) requestBody.get("hazardIds");
        Long assigneeId = requestBody.get("assigneeId") != null ?
            Long.valueOf(requestBody.get("assigneeId").toString()) : null;

        if (hazardIds == null || hazardIds.isEmpty()) {
            return Result.error("请选择要指派的隐患");
        }
        if (assigneeId == null) {
            return Result.error("请选择整改人");
        }

        hazardService.batchAssign(hazardIds, assigneeId);
        return Result.success();
    }

    @PostMapping("/submit-approval")
    public Result<Void> submitApproval(@RequestBody Map<String, Long> requestBody) {
        Long hazardId = requestBody.get("hazardId");
        if (hazardId == null) {
            return Result.error("请选择隐患");
        }

        hazardService.submitApproval(hazardId);
        return Result.success();
    }

    @PostMapping("/approve")
    public Result<Void> approve(@RequestBody Map<String, Object> requestBody) {
        Long hazardId = requestBody.get("hazardId") != null ?
            Long.valueOf(requestBody.get("hazardId").toString()) : null;
        Boolean passed = requestBody.get("passed") != null ?
            Boolean.valueOf(requestBody.get("passed").toString()) : null;
        String remark = requestBody.get("remark") != null ?
            requestBody.get("remark").toString() : null;

        if (hazardId == null) {
            return Result.error("请选择隐患");
        }
        if (passed == null) {
            return Result.error("请选择审批结果");
        }

        hazardService.approve(hazardId, passed, remark);
        return Result.success();
    }

    @GetMapping("/approval-records/{hazardId}")
    public Result<List<ApprovalRecordVO>> getApprovalRecords(@PathVariable Long hazardId) {
        List<ApprovalRecordVO> records = hazardService.getApprovalRecords(hazardId);
        return Result.success(records);
    }

    @GetMapping("/shutdown-windows")
    public Result<List<ShutdownWindowVO>> shutdownWindows() {
        return Result.success(hazardService.getAllShutdownWindows());
    }

    @GetMapping("/shutdown-windows/active")
    public Result<List<ShutdownWindowVO>> activeShutdownWindows() {
        return Result.success(hazardService.getActiveShutdownWindows());
    }

    @PostMapping("/shutdown-windows/create")
    public Result<ShutdownWindowVO> createShutdownWindow(@RequestBody Map<String, Object> body) {
        String deviceCode = (String) body.get("deviceCode");
        String startTimeStr = (String) body.get("startTime");
        String description = (String) body.get("description");

        LocalDateTime startTime = LocalDateTime.parse(startTimeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        ShutdownWindowVO vo = hazardService.createShutdownWindow(deviceCode, startTime, description);
        return Result.success(vo);
    }

    @PostMapping("/shutdown-windows/{id}/close")
    public Result<Void> closeShutdownWindow(@PathVariable Long id) {
        hazardService.closeShutdownWindow(id);
        return Result.success();
    }

    @GetMapping("/shutdown-statistics")
    public Result<List<ShutdownStatisticsVO>> shutdownStatistics(
            @RequestParam(required = false) String windowNo) {
        return Result.success(hazardService.getShutdownStatistics(windowNo));
    }

    @PostMapping("/refresh-overdue")
    public Result<Void> refreshOverdue() {
        hazardService.refreshOverdueStatus();
        return Result.success();
    }

    @GetMapping("/{id}/timeline")
    public Result<List<Map<String, Object>>> getTimeline(@PathVariable Long id) {
        HazardVO detail = hazardService.getDetail(id);
        List<Map<String, Object>> timeline = new java.util.ArrayList<>();

        Map<String, Object> create = new java.util.HashMap<>();
        create.put("action", "create");
        create.put("actionName", "上报");
        create.put("userName", detail.getReporterName());
        create.put("time", detail.getCreateTime());
        create.put("content", "上报隐患: " + detail.getDescription());
        timeline.add(create);

        if (detail.getFollowUps() != null) {
            for (FollowUpVO fu : detail.getFollowUps()) {
                Map<String, Object> item = new java.util.HashMap<>();
                item.put("action", "follow_up");
                item.put("actionName", "跟进上报");
                item.put("userName", fu.getReporterName());
                item.put("time", fu.getReportTime());
                item.put("content", fu.getSupplementaryDesc());
                timeline.add(item);
            }
        }

        if (detail.getRectifyTime() != null) {
            Map<String, Object> item = new java.util.HashMap<>();
            item.put("action", "rectify");
            item.put("actionName", "整改");
            item.put("userName", detail.getRectifyUserName());
            item.put("time", detail.getRectifyTime());
            item.put("content", "整改说明: " + (detail.getRectifyDesc() != null ? detail.getRectifyDesc() : ""));
            timeline.add(item);
        }

        if (detail.getRecheckRecords() != null) {
            for (RecheckRecordVO rr : detail.getRecheckRecords()) {
                Map<String, Object> item = new java.util.HashMap<>();
                item.put("action", "recheck");
                item.put("actionName", "复核" + (rr.getRecheckResult() == 1 ? "通过" : "不通过"));
                item.put("userName", rr.getRecheckUserName());
                item.put("time", rr.getRecheckTime());
                item.put("content", rr.getRecheckRemark() != null ? rr.getRecheckRemark() : "");
                timeline.add(item);
            }
        }

        if (detail.getReviewTime() != null) {
            Map<String, Object> item = new java.util.HashMap<>();
            item.put("action", "review");
            item.put("actionName", "复查" + (detail.getReviewResult() != null && detail.getReviewResult() == 1 ? "通过" : "不通过"));
            item.put("userName", detail.getReviewUserName());
            item.put("time", detail.getReviewTime());
            item.put("content", detail.getReviewRemark() != null ? detail.getReviewRemark() : "");
            timeline.add(item);
        }

        if (detail.getAcceptTime() != null) {
            Map<String, Object> item = new java.util.HashMap<>();
            item.put("action", "accept");
            item.put("actionName", "验收" + (detail.getAcceptResult() != null && detail.getAcceptResult() == 1 ? "通过" : "不通过"));
            item.put("userName", detail.getAcceptUserName());
            item.put("time", detail.getAcceptTime());
            item.put("content", detail.getAcceptRemark() != null ? detail.getAcceptRemark() : "");
            timeline.add(item);
        }

        timeline.sort((a, b) -> {
            LocalDateTime ta = (LocalDateTime) a.get("time");
            LocalDateTime tb = (LocalDateTime) b.get("time");
            if (ta == null && tb == null) return 0;
            if (ta == null) return 1;
            if (tb == null) return -1;
            return ta.compareTo(tb);
        });

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (Map<String, Object> item : timeline) {
            LocalDateTime t = (LocalDateTime) item.get("time");
            if (t != null) {
                item.put("timeText", t.format(fmt));
            }
        }

        return Result.success(hazardService.buildTimeline(id));
    }

    @PostMapping("/merge-decision")
    public Result<Void> handleMergeDecision(@RequestBody MergeDecisionDTO dto) {
        hazardService.handleMergeDecision(dto);
        return Result.success();
    }

    @GetMapping("/merge-requests")
    public Result<List<MergeRequestVO>> getPendingMergeRequests(
            @RequestParam(required = false) String windowNo) {
        return Result.success(hazardService.getPendingMergeRequests(windowNo));
    }
}
