package com.hazard.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import com.alibaba.excel.annotation.write.style.ContentRowHeight;
import com.alibaba.excel.annotation.write.style.HeadRowHeight;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 隐患数据Excel导出DTO
 * 使用EasyExcel注解定义Excel列格式
 */
@Data
@HeadRowHeight(25)
@ContentRowHeight(20)
public class HazardExcelDTO {

    @ExcelProperty(value = "隐患编号", index = 0)
    @ColumnWidth(18)
    private String hazardNo;

    @ExcelProperty(value = "上报人", index = 1)
    @ColumnWidth(12)
    private String reporterName;

    @ExcelProperty(value = "上报人层级", index = 2)
    @ColumnWidth(12)
    private String reporterLevel;

    @ExcelProperty(value = "隐患描述", index = 3)
    @ColumnWidth(40)
    private String description;

    @ExcelProperty(value = "AI分析结果", index = 4)
    @ColumnWidth(50)
    private String aiAnalysis;

    @ExcelProperty(value = "违反法规", index = 5)
    @ColumnWidth(40)
    private String regulations;

    @ExcelProperty(value = "当前状态", index = 6)
    @ColumnWidth(12)
    private String statusText;

    @ExcelProperty(value = "当前处理层级", index = 7)
    @ColumnWidth(14)
    private String currentLevelText;

    @ExcelProperty(value = "当前处理人", index = 8)
    @ColumnWidth(12)
    private String assigneeName;

    @ExcelProperty(value = "整改说明", index = 9)
    @ColumnWidth(40)
    private String rectifyDesc;

    @ExcelProperty(value = "整改人", index = 10)
    @ColumnWidth(12)
    private String rectifyUserName;

    @ExcelProperty(value = "整改时间", index = 11)
    @ColumnWidth(18)
    private String rectifyTime;

    @ExcelProperty(value = "复查人", index = 12)
    @ColumnWidth(12)
    private String reviewUserName;

    @ExcelProperty(value = "复查时间", index = 13)
    @ColumnWidth(18)
    private String reviewTime;

    @ExcelProperty(value = "验收人", index = 14)
    @ColumnWidth(12)
    private String acceptUserName;

    @ExcelProperty(value = "验收时间", index = 15)
    @ColumnWidth(18)
    private String acceptTime;

    @ExcelProperty(value = "上报时间", index = 16)
    @ColumnWidth(18)
    private String createTime;

    @ExcelProperty(value = "处理耗时(小时)", index = 17)
    @ColumnWidth(14)
    private String processingHours;

    // ==================== 停工窗口相关列 ====================

    @ExcelProperty(value = "窗口编号", index = 18)
    @ColumnWidth(24)
    private String windowNo;

    @ExcelProperty(value = "区域等级", index = 19)
    @ColumnWidth(12)
    private String areaLevelName;

    @ExcelProperty(value = "记录标识", index = 20)
    @ColumnWidth(14)
    private String recordType;

    @ExcelProperty(value = "最近复核结论", index = 21)
    @ColumnWidth(14)
    private String latestRecheckResult;

    @ExcelProperty(value = "重点跟踪", index = 22)
    @ColumnWidth(10)
    private String keyTrack;

    @ExcelProperty(value = "逾期时长", index = 23)
    @ColumnWidth(14)
    private String overdueDuration;
}
