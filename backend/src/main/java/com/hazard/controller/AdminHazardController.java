package com.hazard.controller;

import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.service.HazardService;
import com.hazard.vo.ApprovalRecordVO;
import com.hazard.vo.DashboardStatisticsVO;
import com.hazard.vo.HazardVO;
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
 * 处理隐患列表、详情、导出、统计等接口
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/hazard")
@RequiredArgsConstructor
public class AdminHazardController {

    private final HazardService hazardService;

    /**
     * 分页查询隐患列表
     *
     * @param current 当前页
     * @param size 每页条数
     * @param status 状态筛选
     * @param keyword 关键字筛选
     * @return 分页结果
     */
    @GetMapping("/list")
    public Result<PageResult<HazardVO>> list(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String windowNo,
            @RequestParam(required = false) String deviceCode,
            @RequestParam(required = false) Integer areaLevel,
            @RequestParam(required = false) Integer keyTrack,
            @RequestParam(required = false) Integer overdue,
            @RequestParam(required = false) Integer shutdownOnly,
            @RequestParam(required = false) Integer severity,
            @RequestParam(required = false) String factoryArea,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        HazardQueryDTO query = new HazardQueryDTO();
        query.setStatus(status);
        query.setKeyword(keyword);
        query.setWindowNo(windowNo);
        query.setDeviceCode(deviceCode);
        query.setAreaLevel(areaLevel);
        query.setKeyTrack(keyTrack);
        query.setOverdue(overdue);
        query.setShutdownOnly(shutdownOnly);
        query.setSeverity(severity);
        query.setFactoryArea(factoryArea);
        query.setStartDate(startDate);
        query.setEndDate(endDate);

        PageResult<HazardVO> page = hazardService.getPageByQuery(current, size, query);
        return Result.success(page);
    }

    /**
     * 获取隐患详情
     *
     * @param id 隐患ID
     * @return 隐患详情
     */
    @GetMapping("/detail/{id}")
    public Result<HazardVO> detail(@PathVariable Long id) {
        HazardVO vo = hazardService.getDetail(id);
        return Result.success(vo);
    }

    /**
     * 导出隐患列表到Excel
     *
     * @param status 状态筛选
     * @param keyword 关键字筛选
     * @param response HTTP响应
     */
    @GetMapping("/export")
    public void export(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String windowNo,
            @RequestParam(required = false) String deviceCode,
            @RequestParam(required = false) Integer areaLevel,
            @RequestParam(required = false) Integer keyTrack,
            @RequestParam(required = false) Integer overdue,
            @RequestParam(required = false) Integer shutdownOnly,
            @RequestParam(required = false) Integer severity,
            @RequestParam(required = false) String factoryArea,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            HttpServletResponse response) {

        try {
            // 设置响应头
            String filename = "隐患数据_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(filename, StandardCharsets.UTF_8));

            // 导出Excel(与列表同源筛选)
            HazardQueryDTO query = new HazardQueryDTO();
            query.setStatus(status);
            query.setKeyword(keyword);
            query.setWindowNo(windowNo);
            query.setDeviceCode(deviceCode);
            query.setAreaLevel(areaLevel);
            query.setKeyTrack(keyTrack);
            query.setOverdue(overdue);
            query.setShutdownOnly(shutdownOnly);
            query.setSeverity(severity);
            query.setFactoryArea(factoryArea);
            query.setStartDate(startDate);
            query.setEndDate(endDate);
            hazardService.exportExcelByQuery(response.getOutputStream(), query);

        } catch (IOException e) {
            log.error("导出Excel失败", e);
        }
    }

    /**
     * 获取统计数据
     *
     * @return 统计数据
     */
    @GetMapping("/statistics")
    public Result<StatisticsVO> statistics() {
        StatisticsVO vo = hazardService.getStatistics();
        return Result.success(vo);
    }

    // ==================== 新增API接口 ====================

    /**
     * 获取数据统计大屏数据
     *
     * @return 统计大屏数据
     */
    @GetMapping("/dashboard")
    public Result<DashboardStatisticsVO> dashboard() {
        DashboardStatisticsVO vo = hazardService.getDashboardStatistics();
        return Result.success(vo);
    }

    /**
     * 批量导出Excel
     *
     * @param requestBody 请求体，包含hazardIds
     * @param response HTTP响应
     */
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

    /**
     * 批量指派整改人
     *
     * @param requestBody 请求体，包含hazardIds和assigneeId
     * @return 操作结果
     */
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

    /**
     * 提交审批
     *
     * @param requestBody 请求体，包含hazardId
     * @return 操作结果
     */
    @PostMapping("/submit-approval")
    public Result<Void> submitApproval(@RequestBody Map<String, Long> requestBody) {
        Long hazardId = requestBody.get("hazardId");
        if (hazardId == null) {
            return Result.error("请选择隐患");
        }

        hazardService.submitApproval(hazardId);
        return Result.success();
    }

    /**
     * 审批
     *
     * @param requestBody 请求体，包含hazardId、passed、remark
     * @return 操作结果
     */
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

    /**
     * 获取审批记录
     *
     * @param hazardId 隐患ID
     * @return 审批记录列表
     */
    @GetMapping("/approval-records/{hazardId}")
    public Result<List<ApprovalRecordVO>> getApprovalRecords(@PathVariable Long hazardId) {
        List<ApprovalRecordVO> records = hazardService.getApprovalRecords(hazardId);
        return Result.success(records);
    }
}
