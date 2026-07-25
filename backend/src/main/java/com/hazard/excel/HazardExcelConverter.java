package com.hazard.excel;

import com.hazard.common.Constants;
import com.hazard.vo.FollowupVO;
import com.hazard.vo.HazardVO;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 隐患数据Excel转换器(审计版)。
 *
 * 转换规则:
 *  - 每条 HazardVO 至少生成 1 行(主记录行, rowType="主记录")。
 *  - 若该停工主记录有 followups, 每个跟进单独展开为 1 行(rowType="跟进记录"),
 *    跟进列填值, 其它业务列留空, 从而保证跟进可审计而不与主记录字段混淆。
 *  - 普通隐患 followups 为空, 不展开额外行。
 *  - 逾期/时限来源等字段读取 VO 上已由 service 刷新过的持久化值, 与列表/详情/统计完全同口径。
 */
@Component
public class HazardExcelConverter {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 把隐患列表转换为 Excel 行列表(主记录 + 展开的跟进行)。
     */
    public List<HazardExcelDTO> convertList(List<HazardVO> hazardList) {
        List<HazardExcelDTO> rows = new ArrayList<>();
        if (hazardList == null) return rows;
        for (HazardVO vo : hazardList) {
            rows.add(convertMain(vo));
            List<FollowupVO> followups = vo.getFollowups();
            if (followups != null && !followups.isEmpty()) {
                int idx = 0;
                for (FollowupVO f : followups) {
                    idx++;
                    rows.add(convertFollowup(vo, f, idx, followups.size()));
                }
            }
        }
        return rows;
    }

    /** 主记录行 */
    private HazardExcelDTO convertMain(HazardVO vo) {
        HazardExcelDTO dto = new HazardExcelDTO();
        boolean shutdown = vo.getShutdownFlag() != null && vo.getShutdownFlag() == 1;

        dto.setRowType("主记录");
        dto.setHazardNo(vo.getHazardNo());
        dto.setReporterName(nvl(vo.getReporterName()));
        dto.setReporterLevel(vo.getReporterLevel() != null ? Constants.UserLevel.getLevelName(vo.getReporterLevel()) : "-");
        dto.setDescription(nvl(vo.getDescription()));
        dto.setAiAnalysis(formatAiAnalysis(vo.getAiAnalysis()));
        dto.setRegulations(formatRegulations(vo.getRegulations()));
        dto.setStatusText(vo.getStatus() != null ? Constants.HazardStatus.getStatusName(vo.getStatus()) : "-");
        dto.setCurrentLevelText(vo.getCurrentLevel() != null ? Constants.UserLevel.getLevelName(vo.getCurrentLevel()) : "-");
        dto.setAssigneeName(nvl(vo.getAssigneeName()));
        dto.setRectifyDesc(nvl(vo.getRectifyDesc()));
        dto.setRectifyUserName(nvl(vo.getRectifyUserName()));
        dto.setRectifyTime(formatDateTime(vo.getRectifyTime()));
        dto.setReviewUserName(nvl(vo.getReviewUserName()));
        dto.setReviewTime(formatDateTime(vo.getReviewTime()));
        dto.setAcceptUserName(nvl(vo.getAcceptUserName()));
        dto.setAcceptTime(formatDateTime(vo.getAcceptTime()));
        dto.setCreateTime(formatDateTime(vo.getCreateTime()));
        dto.setProcessingHours(calculateProcessingHours(vo));

        // 停工窗口字段
        dto.setWindowNo(shutdown ? nvl(vo.getWindowNo()) : "-");
        dto.setDeviceName(shutdown ? nvl(vo.getDeviceName()) : "-");
        dto.setAreaLevel(shutdown && vo.getAreaLevel() != null ? vo.getAreaLevel() : "-");
        dto.setCheckPoint(shutdown ? nvl(vo.getCheckPoint()) : "-");
        dto.setShutdownCategoryName(shutdown ? nvl(vo.getShutdownCategoryName()) : "-");
        dto.setHighRiskText(shutdown ? (vo.getHighRisk() != null && vo.getHighRisk() == 1 ? "是" : "否") : "-");
        dto.setRectifyDeadlineText(shutdown && vo.getRectifyDeadlineText() != null ? vo.getRectifyDeadlineText() : "-");
        dto.setDeadlineSourceText(shutdown && vo.getDeadlineSourceText() != null ? vo.getDeadlineSourceText() : "-");
        dto.setOverdueText(shutdown ? (vo.getIsOverdue() != null && vo.getIsOverdue() == 1 ? "是" : "否") : "-");
        dto.setOverdueDurationText(shutdown && vo.getOverdueDurationText() != null ? vo.getOverdueDurationText() : "-");
        dto.setLastRecheckResultText(shutdown && vo.getLastRecheckResultText() != null ? vo.getLastRecheckResultText() : "-");
        dto.setKeyTrackText(shutdown ? (vo.getKeyTrack() != null && vo.getKeyTrack() == 1 ? "是" : "否") : "-");

        // 跟进统计(主记录行汇总)
        List<FollowupVO> followups = vo.getFollowups();
        int fuCount = followups == null ? 0 : followups.size();
        dto.setFollowupCount(shutdown ? fuCount : null);

        return dto;
    }

    /** 跟进行 */
    private HazardExcelDTO convertFollowup(HazardVO vo, FollowupVO f, int idx, int total) {
        HazardExcelDTO dto = new HazardExcelDTO();
        dto.setRowType("跟进记录");
        // 关联主记录: 只填关键标识列, 其它业务列留空, 避免与主记录混淆
        dto.setHazardNo(vo.getHazardNo());
        dto.setWindowNo(vo.getWindowNo() != null ? vo.getWindowNo() : "-");
        dto.setDeviceName(vo.getDeviceName() != null ? vo.getDeviceName() : "-");
        dto.setCheckPoint(vo.getCheckPoint() != null ? vo.getCheckPoint() : "-");
        dto.setStatusText(vo.getStatus() != null ? Constants.HazardStatus.getStatusName(vo.getStatus()) : "-");

        dto.setFollowupCount(total);
        dto.setFollowupIndex(idx);
        dto.setFollowupReporter(f.getReporterName() != null ? f.getReporterName() : "-");
        dto.setFollowupTime(f.getReportTimeText() != null ? f.getReportTimeText()
                : (f.getReportTime() != null ? f.getReportTime().format(DATE_FORMATTER) : "-"));
        dto.setFollowupDesc(f.getSupplementDesc() != null && !f.getSupplementDesc().isEmpty()
                ? f.getSupplementDesc() : "(无补充描述)");
        List<String> images = f.getImageUrlList();
        int imgCount = images == null ? 0 : images.size();
        dto.setFollowupImageCount(imgCount);
        dto.setFollowupImageSummary(imgCount > 0 ? String.join(" | ", images) : "-");

        return dto;
    }

    private String nvl(String s) { return s != null ? s : "-"; }

    private String formatAiAnalysis(String aiAnalysis) {
        if (aiAnalysis == null || aiAnalysis.isEmpty()) return "-";
        return aiAnalysis.length() > 200 ? aiAnalysis.substring(0, 200) + "..." : aiAnalysis;
    }

    private String formatRegulations(List<?> regulations) {
        if (regulations == null || regulations.isEmpty()) return "-";
        StringBuilder sb = new StringBuilder();
        for (Object reg : regulations) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(reg.toString());
        }
        String result = sb.toString();
        return result.length() > 200 ? result.substring(0, 200) + "..." : result;
    }

    private String formatDateTime(LocalDateTime dt) {
        return dt != null ? dt.format(DATE_FORMATTER) : "-";
    }

    private String calculateProcessingHours(HazardVO vo) {
        if (vo.getCreateTime() == null) return "-";
        LocalDateTime end;
        if (vo.getStatus() != null && vo.getStatus() == Constants.HazardStatus.CLOSED && vo.getAcceptTime() != null) {
            end = vo.getAcceptTime();
        } else {
            end = LocalDateTime.now();
        }
        long hours = Duration.between(vo.getCreateTime(), end).toHours();
        return hours < 24 ? hours + "小时" : (hours / 24) + "天" + (hours % 24) + "小时";
    }
}
