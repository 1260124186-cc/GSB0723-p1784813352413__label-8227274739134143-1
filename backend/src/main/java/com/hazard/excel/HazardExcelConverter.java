package com.hazard.excel;

import com.hazard.common.Constants;
import com.hazard.vo.HazardVO;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class HazardExcelConverter {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public List<HazardExcelDTO> convertList(List<HazardVO> hazardList) {
        return hazardList.stream()
                .map(this::convertWithShutdown)
                .collect(Collectors.toList());
    }

    public List<HazardExcelDTO> convertListWithShutdown(List<HazardVO> hazardList) {
        return hazardList.stream()
                .map(this::convertWithShutdown)
                .collect(Collectors.toList());
    }

    public HazardExcelDTO convertWithShutdown(HazardVO vo) {
        HazardExcelDTO dto = new HazardExcelDTO();

        dto.setHazardNo(vo.getHazardNo() != null ? vo.getHazardNo() : "-");
        dto.setWindowNo(vo.getWindowNo() != null ? vo.getWindowNo() : "-");
        dto.setAreaLevelText(vo.getAreaLevelText() != null ? vo.getAreaLevelText() : "-");
        dto.setRecordTypeText(vo.getRecordTypeText() != null ? vo.getRecordTypeText() : "普通隐患");
        dto.setFollowUpCount(vo.getFollowUpCount() != null ? vo.getFollowUpCount() : 0);
        dto.setDescription(vo.getDescription() != null ? vo.getDescription() : "-");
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

        dto.setRecheckResultText(vo.getRecheckResultText() != null ? vo.getRecheckResultText() : "-");
        dto.setFocusTrackText(vo.getIsFocusTrack() != null && vo.getIsFocusTrack() == 1 ? "是" : "否");
        dto.setOverdueDurationText(vo.getOverdueDurationText() != null ? vo.getOverdueDurationText() : "-");

        dto.setAcceptUserName(vo.getAcceptUserName() != null ? vo.getAcceptUserName() : "-");
        dto.setAcceptTime(formatDateTime(vo.getAcceptTime()));

        dto.setCreateTime(formatDateTime(vo.getCreateTime()));
        dto.setProcessingHours(calculateProcessingHours(vo));

        return dto;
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
