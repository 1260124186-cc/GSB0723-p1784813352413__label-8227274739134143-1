package com.hazard.controller;

import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.service.HazardService;
import com.hazard.vo.ApprovalRecordVO;
import com.hazard.vo.DashboardStatisticsVO;
import com.hazard.vo.HazardVO;
import com.hazard.vo.ShutdownStatisticsVO;
import com.hazard.vo.StatisticsVO;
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

/**
 * 管理后台隐患管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/hazard")
@RequiredArgsConstructor
public class AdminHazardController {

    private final HazardService hazardService;

    /**
     * 分页查询隐患列表(支持停工窗口筛选)
     */
    @GetMapping("/list")
    public Result<PageResult<HazardVO>> list(HazardQueryDTO query) {
        PageResult<HazardVO> page = hazardService.getPage(query);
        return Result.success(page);
    }

    /**
     * 获取隐患详情
     */
    @GetMapping("/detail/{id}")
    public Result<HazardVO> detail(@PathVariable Long id) {
        HazardVO vo = hazardService.getDetail(id);
        return Result.success(vo);
    }

    /**
     * 导出隐患列表到Excel(支持停工窗口筛选, 与列表口径一致)
     */
    @GetMapping("/export")
    public void export(HazardQueryDTO query, HttpServletResponse response) {
        try {
            String filename = "隐患数据_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(filename, StandardCharsets.UTF_8));
            hazardService.exportExcel(response.getOutputStream(), query);
        } catch (IOException e) {
            log.error("导出Excel失败", e);
        }
    }

    /**
     * 获取常规统计数据
     */
    @GetMapping("/statistics")
    public Result<StatisticsVO> statistics() {
        return Result.success(hazardService.getStatistics());
    }

    /**
     * 停工窗口维度统计
     * @param windowNo 窗口编号(空则汇总全部停工窗口)
     */
    @GetMapping("/shutdown-statistics")
    public Result<ShutdownStatisticsVO> shutdownStatistics(
            @RequestParam(required = false) String windowNo) {
        return Result.success(hazardService.getShutdownStatistics(windowNo));
    }

    /**
     * 高风险复核(后台也可操作, 权限: 班组长及以上)
     */
    @PostMapping("/recheck")
    public Result<Void> recheck(@RequestBody Map<String, Object> body) {
        Long hazardId = body.get("hazardId") != null ? Long.valueOf(body.get("hazardId").toString()) : null;
        Boolean passed = body.get("passed") != null ? Boolean.valueOf(body.get("passed").toString()) : null;
        String remark = body.get("remark") != null ? body.get("remark").toString() : null;
        if (hazardId == null) return Result.error("请选择隐患");
        if (passed == null) return Result.error("请选择复核结果");

        RecheckDTO dto = new RecheckDTO();
        dto.setPassed(passed);
        dto.setRemark(remark);
        hazardService.recheck(hazardId, dto);
        return Result.success();
    }

    // ==================== 原有能力保持 ====================

    @GetMapping("/dashboard")
    public Result<DashboardStatisticsVO> dashboard() {
        return Result.success(hazardService.getDashboardStatistics());
    }

    @PostMapping("/batch-export")
    public void batchExport(@RequestBody Map<String, List<Long>> requestBody, HttpServletResponse response) {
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
        if (hazardIds == null || hazardIds.isEmpty()) return Result.error("请选择要指派的隐患");
        if (assigneeId == null) return Result.error("请选择整改人");
        hazardService.batchAssign(hazardIds, assigneeId);
        return Result.success();
    }

    @PostMapping("/submit-approval")
    public Result<Void> submitApproval(@RequestBody Map<String, Long> requestBody) {
        Long hazardId = requestBody.get("hazardId");
        if (hazardId == null) return Result.error("请选择隐患");
        hazardService.submitApproval(hazardId);
        return Result.success();
    }

    @PostMapping("/approve")
    public Result<Void> approve(@RequestBody Map<String, Object> requestBody) {
        Long hazardId = requestBody.get("hazardId") != null ?
            Long.valueOf(requestBody.get("hazardId").toString()) : null;
        Boolean passed = requestBody.get("passed") != null ?
            Boolean.valueOf(requestBody.get("passed").toString()) : null;
        String remark = requestBody.get("remark") != null ? requestBody.get("remark").toString() : null;
        if (hazardId == null) return Result.error("请选择隐患");
        if (passed == null) return Result.error("请选择审批结果");
        hazardService.approve(hazardId, passed, remark);
        return Result.success();
    }

    @GetMapping("/approval-records/{hazardId}")
    public Result<List<ApprovalRecordVO>> getApprovalRecords(@PathVariable Long hazardId) {
        return Result.success(hazardService.getApprovalRecords(hazardId));
    }
}
