package com.hazard.service;

import com.hazard.common.BusinessException;
import com.hazard.common.Constants;
import com.hazard.common.ErrorCode;

import java.time.LocalDateTime;

/**
 * 停工窗口整改时限计算器（纯逻辑，无副作用，便于单元测试）
 *
 * 时限口径：
 * - 区域等级默认时限：甲类 4h / 乙类 8h / 丙类 24h
 * - 装置 + 班次维度：公用工程(GY)夜班问题需在“次日 10:00 前”整改，白班 24h
 *   （夜班判定：上报时间落在 20:00 ~ 次日 06:00）
 * - 若同时命中区域等级与装置班次规则，取“更紧(更早)”的时限
 *
 * 手工整改时限：
 * - 手工指定更短(不晚于默认) => 直接采用
 * - 手工指定更长(晚于默认)   => 仅班组长及以上(level>=2)可保存，否则拒绝
 */
public final class ShutdownDeadlineCalculator {

    /** 夜班开始小时(含) */
    public static final int NIGHT_START_HOUR = 20;
    /** 夜班结束小时(不含) */
    public static final int NIGHT_END_HOUR = 6;
    /** 公用工程夜班问题次日整改截止小时 */
    public static final int GY_NIGHT_DEADLINE_HOUR = 10;

    private ShutdownDeadlineCalculator() {}

    /**
     * 计算默认整改时限（区域等级 + 装置&班次，取更紧者）
     *
     * @param areaLevel  区域等级(1甲 2乙 3丙 4其它)
     * @param deviceCode 装置简称(YLQ1/YLQ2/FCT/GY)
     * @param createTime 上报时间
     * @return 默认整改时限
     */
    public static LocalDateTime calculateDefault(Integer areaLevel, String deviceCode, LocalDateTime createTime) {
        LocalDateTime areaDeadline = calculateByAreaLevel(areaLevel, createTime);
        LocalDateTime deviceDeadline = calculateByDeviceShift(deviceCode, createTime);

        if (areaDeadline == null) {
            return deviceDeadline != null ? deviceDeadline : createTime.plusHours(24);
        }
        if (deviceDeadline == null) {
            return areaDeadline;
        }
        // 取更紧(更早)的时限
        return deviceDeadline.isBefore(areaDeadline) ? deviceDeadline : areaDeadline;
    }

    /**
     * 区域等级默认时限
     */
    public static LocalDateTime calculateByAreaLevel(Integer areaLevel, LocalDateTime createTime) {
        if (areaLevel == null) {
            return null;
        }
        return switch (areaLevel) {
            case Constants.AreaLevel.JIA -> createTime.plusHours(4);
            case Constants.AreaLevel.YI -> createTime.plusHours(8);
            case Constants.AreaLevel.BING -> createTime.plusHours(24);
            default -> createTime.plusHours(24);
        };
    }

    /**
     * 装置 + 班次时限：仅公用工程(GY)有特殊夜班规则
     * - 夜班(20:00~次日06:00)上报：次日 10:00 前
     * - 白班上报：24h
     * 其它装置返回 null(交由区域等级决定)
     */
    public static LocalDateTime calculateByDeviceShift(String deviceCode, LocalDateTime createTime) {
        if (!Constants.ShutdownDevice.GY.equals(deviceCode)) {
            return null;
        }
        if (isNightShift(createTime)) {
            return createTime.toLocalDate().plusDays(1).atTime(GY_NIGHT_DEADLINE_HOUR, 0);
        }
        return createTime.plusHours(24);
    }

    /**
     * 夜班判定：上报时间在 20:00(含) ~ 次日 06:00(不含)
     */
    public static boolean isNightShift(LocalDateTime time) {
        int hour = time.getHour();
        return hour >= NIGHT_START_HOUR || hour < NIGHT_END_HOUR;
    }

    /**
     * 结合手工时限得出最终时限
     *
     * @param areaLevel      区域等级
     * @param deviceCode     装置简称
     * @param manualDeadline 手工指定时限(可空)
     * @param userLevel      当前用户层级
     * @param createTime     上报时间
     * @return 最终整改时限
     */
    public static LocalDateTime resolve(Integer areaLevel, String deviceCode,
                                        LocalDateTime manualDeadline, Integer userLevel,
                                        LocalDateTime createTime) {
        LocalDateTime defaultDeadline = calculateDefault(areaLevel, deviceCode, createTime);
        if (manualDeadline == null) {
            return defaultDeadline;
        }
        // 手工更短(不晚于默认) => 采用
        if (!manualDeadline.isAfter(defaultDeadline)) {
            return manualDeadline;
        }
        // 手工更长 => 仅班组长及以上可保存
        if (userLevel != null && userLevel >= Constants.UserLevel.LEVEL_2) {
            return manualDeadline;
        }
        throw BusinessException.of(ErrorCode.SHUTDOWN_DEADLINE_LEVEL_ERROR);
    }
}
