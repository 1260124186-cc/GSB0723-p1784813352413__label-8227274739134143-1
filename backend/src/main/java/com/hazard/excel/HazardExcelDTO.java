package com.hazard.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import com.alibaba.excel.annotation.write.style.ContentRowHeight;
import com.alibaba.excel.annotation.write.style.HeadRowHeight;
import lombok.Data;

/**
 * 隐患数据Excel导出DTO(审计版)。
 *
 * 同一停工主记录可能在Excel中展开为多行:
 *  - 第1行: 主记录行 (行类型=主记录), 跟进条数为N
 *  - 后续N行: 跟进记录行 (行类型=跟进记录), 只有跟进相关列填值, 其余列为空以保持可读
 * 这样跟进的"上报人/上报时间/补充描述/现场照片摘要"都在Excel里可审计, 不必去详情页查看。
 */
@Data
@HeadRowHeight(25)
@ContentRowHeight(20)
public class HazardExcelDTO {

    @ExcelProperty(value = "行类型", index = 0)
    @ColumnWidth(10)
    private String rowType;

    @ExcelProperty(value = "隐患编号", index = 1)
    @ColumnWidth(18)
    private String hazardNo;

    @ExcelProperty(value = "上报人", index = 2)
    @ColumnWidth(12)
    private String reporterName;

    @ExcelProperty(value = "上报人层级", index = 3)
    @ColumnWidth(12)
    private String reporterLevel;

    @ExcelProperty(value = "隐患描述", index = 4)
    @ColumnWidth(40)
    private String description;

    @ExcelProperty(value = "AI分析结果", index = 5)
    @ColumnWidth(50)
    private String aiAnalysis;

    @ExcelProperty(value = "违反法规", index = 6)
    @ColumnWidth(40)
    private String regulations;

    @ExcelProperty(value = "当前状态", index = 7)
    @ColumnWidth(12)
    private String statusText;

    @ExcelProperty(value = "当前处理层级", index = 8)
    @ColumnWidth(14)
    private String currentLevelText;

    @ExcelProperty(value = "当前处理人", index = 9)
    @ColumnWidth(12)
    private String assigneeName;

    @ExcelProperty(value = "整改说明", index = 10)
    @ColumnWidth(40)
    private String rectifyDesc;

    @ExcelProperty(value = "整改人", index = 11)
    @ColumnWidth(12)
    private String rectifyUserName;

    @ExcelProperty(value = "整改时间", index = 12)
    @ColumnWidth(18)
    private String rectifyTime;

    @ExcelProperty(value = "复查人", index = 13)
    @ColumnWidth(12)
    private String reviewUserName;

    @ExcelProperty(value = "复查时间", index = 14)
    @ColumnWidth(18)
    private String reviewTime;

    @ExcelProperty(value = "验收人", index = 15)
    @ColumnWidth(12)
    private String acceptUserName;

    @ExcelProperty(value = "验收时间", index = 16)
    @ColumnWidth(18)
    private String acceptTime;

    @ExcelProperty(value = "上报时间", index = 17)
    @ColumnWidth(18)
    private String createTime;

    @ExcelProperty(value = "处理耗时", index = 18)
    @ColumnWidth(14)
    private String processingHours;

    // ==================== 停工窗口字段 ====================

    @ExcelProperty(value = "窗口编号", index = 19)
    @ColumnWidth(24)
    private String windowNo;

    @ExcelProperty(value = "装置", index = 20)
    @ColumnWidth(14)
    private String deviceName;

    @ExcelProperty(value = "区域等级", index = 21)
    @ColumnWidth(10)
    private String areaLevel;

    @ExcelProperty(value = "检查点位", index = 22)
    @ColumnWidth(20)
    private String checkPoint;

    @ExcelProperty(value = "停工隐患分类", index = 23)
    @ColumnWidth(20)
    private String shutdownCategoryName;

    @ExcelProperty(value = "是否高风险", index = 24)
    @ColumnWidth(10)
    private String highRiskText;

    @ExcelProperty(value = "整改时限", index = 25)
    @ColumnWidth(18)
    private String rectifyDeadlineText;

    @ExcelProperty(value = "时限来源", index = 26)
    @ColumnWidth(10)
    private String deadlineSourceText;

    @ExcelProperty(value = "是否逾期", index = 27)
    @ColumnWidth(10)
    private String overdueText;

    @ExcelProperty(value = "逾期时长", index = 28)
    @ColumnWidth(14)
    private String overdueDurationText;

    @ExcelProperty(value = "最近一次复核结论", index = 29)
    @ColumnWidth(14)
    private String lastRecheckResultText;

    @ExcelProperty(value = "重点跟踪", index = 30)
    @ColumnWidth(10)
    private String keyTrackText;

    // ==================== 跟进(可审计)字段 ====================

    @ExcelProperty(value = "跟进条数", index = 31)
    @ColumnWidth(10)
    private Integer followupCount;

    @ExcelProperty(value = "跟进序号", index = 32)
    @ColumnWidth(10)
    private Integer followupIndex;

    @ExcelProperty(value = "跟进上报人", index = 33)
    @ColumnWidth(14)
    private String followupReporter;

    @ExcelProperty(value = "跟进上报时间", index = 34)
    @ColumnWidth(18)
    private String followupTime;

    @ExcelProperty(value = "跟进补充描述", index = 35)
    @ColumnWidth(40)
    private String followupDesc;

    @ExcelProperty(value = "跟进现场照片数", index = 36)
    @ColumnWidth(14)
    private Integer followupImageCount;

    @ExcelProperty(value = "跟进照片URL摘要", index = 37)
    @ColumnWidth(60)
    private String followupImageSummary;
}
