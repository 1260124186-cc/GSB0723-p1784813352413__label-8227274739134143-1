package com.hazard.excel;

import com.hazard.common.Constants;
import com.hazard.vo.HazardVO;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 隐患数据Excel转换器
 */
@Component
public class HazardExcelConverter {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public List<HazardExcelDTO> convertList(List<HazardVO> hazardList) {
        return hazardList.stream()
                .map(this::convert)
                .collect(Collectors.toList());
    }

    public HazardExcelDTO convert(HazardVO vo) {
        HazardExcelDTO dto = new HazardExcelDTO();

        dto.setHazardNo(vo.getHazardNo());
        dto.setDescription(vo.getDescription());
        dto.setAiAnalysis(formatAiAnalysis(vo.getAiAnalysis()));

        dto.setReporterName(vo.getReporterName() != null ? vo.getReporterName() : "-");
        dto.setReporterLevel(vo.getReporterLevel() != null ?
                Constants.UserLevel.getLevelName(vo.getReporterLevel()) : "-");

        dto.setRegulations(formatRegulations(vo.getRegulations()));

        dto.setStatusText(Constants.HazardStatus.getStatusName(vo.getStatus()));
        dto.setCurrentLevelText(vo.getCurrentLevel() != null ?
                Constants.UserLevel.getLevelName(vo.getCurrentLevel()) : "-");

        dto.setAssigneeName(vo.getAssigneeName() != null ? vo.getAssigneeName() : "-");

        dto.setRectifyDesc(vo.getRectifyDesc() != null ? vo.getRectifyDesc() : "-");
        dto.setRectifyUserName(vo.getRectifyUserName() != null ? vo.getRectifyUserName() : "-");
        dto.setRectifyTime(formatDateTime(vo.getRectifyTime()));

        dto.setReviewUserName(vo.getReviewUserName() != null ? vo.getReviewUserName() : "-");
        dto.setReviewTime(formatDateTime(vo.getReviewTime()));

        dto.setAcceptUserName(vo.getAcceptUserName() != null ? vo.getAcceptUserName() : "-");
        dto.setAcceptTime(formatDateTime(vo.getAcceptTime()));

        dto.setCreateTime(formatDateTime(vo.getCreateTime()));
        dto.setProcessingHours(calculateProcessingHours(vo));

        // ==================== 停工窗口字段 ====================
        dto.setWindowNo(vo.getWindowNo() != null ? vo.getWindowNo() : "-");
        dto.setAreaLevelName(vo.getShutdownWindowId() != null
                ? Constants.AreaLevel.getLevelName(vo.getAreaLevel()) : "-");
        dto.setRecordType(vo.getShutdownWindowId() == null ? "-"
                : (vo.getIsFollow() != null && vo.getIsFollow() == 1 ? "跟进记录" : "主记录"));
        dto.setLatestRecheckResult(vo.getLatestRecheckResult() != null ? vo.getLatestRecheckResult() : "-");
        dto.setKeyTrack(vo.getKeyTrack() != null && vo.getKeyTrack() == 1 ? "是" : "否");
        dto.setOverdueDuration(formatOverdueDuration(vo));

        return dto;
    }

    /**
     * 逾期时长格式化
     */
    private String formatOverdueDuration(HazardVO vo) {
        if (vo.getShutdownWindowId() == null) {
            return "-";
        }
        boolean overdue = Boolean.TRUE.equals(vo.getOverdue());
        if (!overdue) {
            return "未逾期";
        }
        Long hours = vo.getOverdueDuration();
        if (hours == null || hours <= 0) {
            return "已逾期";
        }
        if (hours < 24) {
            return hours + "小时";
        }
        return (hours / 24) + "天" + (hours % 24) + "小时";
    }

    private String formatAiAnalysis(String aiAnalysis) {
        if (aiAnalysis == null || aiAnalysis.isEmpty()) {
            return "-";
        }
        if (aiAnalysis.length() > 200) {
            return aiAnalysis.substring(0, 200) + "...";
        }
        return aiAnalysis;
    }

    private String formatRegulations(List<?> regulations) {
        if (regulations == null || regulations.isEmpty()) {
            return "-";
        }

        StringBuilder sb = new StringBuilder();
        for (Object reg : regulations) {
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(reg.toString());
        }

        String result = sb.toString();
        if (result.length() > 200) {
            return result.substring(0, 200) + "...";
        }
        return result;
    }

    private String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "-";
        }
        return dateTime.format(DATE_FORMATTER);
    }

    private String calculateProcessingHours(HazardVO vo) {
        if (vo.getCreateTime() == null) {
            return "-";
        }

        LocalDateTime endTime;
        if (vo.getStatus() == Constants.HazardStatus.CLOSED && vo.getAcceptTime() != null) {
            endTime = vo.getAcceptTime();
        } else {
            endTime = LocalDateTime.now();
        }

        Duration duration = Duration.between(vo.getCreateTime(), endTime);
        long hours = duration.toHours();

        if (hours < 24) {
            return hours + "小时";
        } else {
            long days = hours / 24;
            long remainingHours = hours % 24;
            return days + "天" + remainingHours + "小时";
        }
    }
}
