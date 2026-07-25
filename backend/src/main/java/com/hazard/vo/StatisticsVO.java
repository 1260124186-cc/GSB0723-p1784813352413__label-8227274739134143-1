package com.hazard.vo;

import lombok.Data;

/**
 * 统计数据视图对象
 */
@Data
public class StatisticsVO {

    /** 总数 */
    private Integer total = 0;

    /** 待处理 */
    private Integer pending = 0;

    /** 已推送 */
    private Integer pushed = 0;

    /** 整改中 */
    private Integer rectifying = 0;

    /** 待复查 */
    private Integer reviewing = 0;

    /** 待验收 */
    private Integer accepting = 0;

    /** 已闭环 */
    private Integer closed = 0;

    /** 处理中（包含已推送、整改中、待复查、待验收） */
    private Integer processing = 0;

    /** 整改率（百分比） */
    private Double rectifyRate = 0.0;

    /** 停工窗口维度统计 */
    private ShutdownStatistics shutdown = new ShutdownStatistics();

    /**
     * 停工窗口维度统计块
     * 口径：仅统计停工窗口主记录(shutdown_window_id 非空 且 is_follow=0)
     */
    @Data
    public static class ShutdownStatistics {
        /** 总数 */
        private Integer total = 0;
        /** 整改中 */
        private Integer rectifying = 0;
        /** 待复核 */
        private Integer rechecking = 0;
        /** 待验收 */
        private Integer accepting = 0;
        /** 已完成(已闭环) */
        private Integer closed = 0;
        /** 逾期数 */
        private Integer overdue = 0;
        /** 重点跟踪数 */
        private Integer keyTrack = 0;
    }
}
