package com.hazard.vo;

import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * 数据统计大屏视图对象
 */
@Data
public class DashboardStatisticsVO {

    // 基础统计
    private BasicStatistics basic;

    // 按厂区统计
    private List<FactoryAreaStatistics> factoryAreaList;

    // 按类型统计
    private List<HazardTypeStatistics> hazardTypeList;

    // 按严重度统计
    private List<SeverityStatistics> severityList;

    // 按闭环时长统计
    private CloseDurationStatistics closeDuration;

    // 趋势数据
    private List<TrendStatistics> trendList;

    /**
     * 基础统计
     */
    @Data
    public static class BasicStatistics {
        private Integer total;
        private Integer pending;
        private Integer processing;
        private Integer closed;
        private Double rectifyRate;
        private Integer todayNew;
        private Integer todayClosed;
    }

    /**
     * 厂区统计
     */
    @Data
    public static class FactoryAreaStatistics {
        private String factoryArea;
        private Integer total;
        private Integer pending;
        private Integer processing;
        private Integer closed;
        private Double rate;
    }

    /**
     * 类型统计
     */
    @Data
    public static class HazardTypeStatistics {
        private String hazardType;
        private Integer count;
        private Double percentage;
    }

    /**
     * 严重度统计
     */
    @Data
    public static class SeverityStatistics {
        private Integer severity;
        private String severityName;
        private Integer count;
        private Integer pending;
        private Integer closed;
    }

    /**
     * 闭环时长统计
     */
    @Data
    public static class CloseDurationStatistics {
        private Double avgDuration;
        private Integer within24h;
        private Integer within72h;
        private Integer over72h;
        private List<DurationRange> ranges;
    }

    /**
     * 时长范围
     */
    @Data
    public static class DurationRange {
        private String range;
        private Integer count;
        private Double percentage;
    }

    /**
     * 趋势统计
     */
    @Data
    public static class TrendStatistics {
        private String date;
        private Integer newCount;
        private Integer closedCount;
    }
}
