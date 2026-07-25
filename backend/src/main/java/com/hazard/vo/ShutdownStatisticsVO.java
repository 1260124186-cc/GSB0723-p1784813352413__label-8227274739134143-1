package com.hazard.vo;

import lombok.Data;

import java.util.List;

/**
 * 停工窗口维度统计VO
 */
@Data
public class ShutdownStatisticsVO {

    /** 窗口编号(为null时表示全部停工窗口汇总) */
    private String windowNo;

    /** 总数(主记录数, 跟进记录不计入) */
    private Integer total = 0;

    /** 整改中 */
    private Integer rectifying = 0;

    /** 待复核(高风险) */
    private Integer rechecking = 0;

    /** 待复查 */
    private Integer reviewing = 0;

    /** 待验收 */
    private Integer accepting = 0;

    /** 已完成(已闭环) */
    private Integer closed = 0;

    /** 逾期数 */
    private Integer overdue = 0;

    /** 重点跟踪数 */
    private Integer keyTrack = 0;

    /** 高风险数 */
    private Integer highRisk = 0;

    /** 按分类统计 */
    private List<CategoryCount> byCategory;

    /** 按区域等级统计 */
    private List<CategoryCount> byAreaLevel;

    /** 按装置统计 */
    private List<CategoryCount> byDevice;

    @Data
    public static class CategoryCount {
        private String code;
        private String name;
        private Integer count = 0;
        private Integer overdue = 0;
        private Integer keyTrack = 0;
    }
}
