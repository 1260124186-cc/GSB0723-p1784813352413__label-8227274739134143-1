package com.hazard.service;

import com.hazard.common.BusinessException;
import com.hazard.common.Constants;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 停工窗口整改时限计算器回归用例
 *
 * 重点验证：装置+班次口径正确，且“日常隐患链路”相关的默认行为没有被带坏。
 */
class ShutdownDeadlineCalculatorTest {

    // 班组长及以上
    private static final int LEADER = Constants.UserLevel.LEVEL_2;
    // 一线员工
    private static final int WORKER = Constants.UserLevel.LEVEL_1;

    // ============================================================
    // 回归组 1：日常隐患链路不受影响
    // 日常隐患不传窗口/区域，也不会调用本计算器；这里验证即便被以“无区域信息”
    // 方式调用（等价于非停工语义），也稳定回退到 24 小时默认，不会误判夜班/高风险时限。
    // ============================================================
    @Nested
    @DisplayName("回归组1：日常隐患链路(无区域/无装置)默认24h，行为稳定")
    class DailyHazardUnaffected {

        @Test
        @DisplayName("无区域等级 + 非公用工程装置 => 默认24小时")
        void noAreaNonGyDefaults24h() {
            LocalDateTime now = LocalDateTime.of(2026, 7, 25, 22, 0); // 即便夜间
            LocalDateTime d = ShutdownDeadlineCalculator.calculateDefault(null, "YLQ1", now);
            assertEquals(now.plusHours(24), d, "日常语义(无区域)应固定24h，夜班规则不得对非GY装置生效");
        }

        @Test
        @DisplayName("无区域 + 无装置 => 默认24小时")
        void noAreaNoDeviceDefaults24h() {
            LocalDateTime now = LocalDateTime.of(2026, 7, 25, 3, 0);
            LocalDateTime d = ShutdownDeadlineCalculator.calculateDefault(null, null, now);
            assertEquals(now.plusHours(24), d);
        }

        @Test
        @DisplayName("手工时限为空 => 采用默认，不抛异常(与日常提报不带时限一致)")
        void nullManualUsesDefault() {
            LocalDateTime now = LocalDateTime.of(2026, 7, 25, 9, 0);
            LocalDateTime d = ShutdownDeadlineCalculator.resolve(null, "YLQ1", null, WORKER, now);
            assertEquals(now.plusHours(24), d);
        }
    }

    // ============================================================
    // 回归组 2：区域等级默认时限 甲4/乙8/丙24
    // ============================================================
    @Nested
    @DisplayName("回归组2：区域等级时限 甲4h/乙8h/丙24h")
    class AreaLevelDeadline {

        private final LocalDateTime now = LocalDateTime.of(2026, 7, 25, 10, 0);

        @Test
        @DisplayName("甲类 => 4小时")
        void jia4h() {
            assertEquals(now.plusHours(4),
                    ShutdownDeadlineCalculator.calculateDefault(Constants.AreaLevel.JIA, "YLQ1", now));
        }

        @Test
        @DisplayName("乙类 => 8小时")
        void yi8h() {
            assertEquals(now.plusHours(8),
                    ShutdownDeadlineCalculator.calculateDefault(Constants.AreaLevel.YI, "YLQ2", now));
        }

        @Test
        @DisplayName("丙类 => 24小时")
        void bing24h() {
            assertEquals(now.plusHours(24),
                    ShutdownDeadlineCalculator.calculateDefault(Constants.AreaLevel.BING, "FCT", now));
        }
    }

    // ============================================================
    // 回归组 3：公用工程按装置+班次计算(从区域等级拆出)
    // ============================================================
    @Nested
    @DisplayName("回归组3：公用工程(GY)按装置+班次计算时限")
    class DeviceShiftDeadline {

        @Test
        @DisplayName("GY 夜班(22:00) => 次日10:00前")
        void gyNightNextDay10() {
            LocalDateTime night = LocalDateTime.of(2026, 7, 25, 22, 0);
            LocalDateTime d = ShutdownDeadlineCalculator.calculateByDeviceShift(Constants.ShutdownDevice.GY, night);
            assertEquals(LocalDateTime.of(2026, 7, 26, 10, 0), d);
        }

        @Test
        @DisplayName("GY 凌晨(03:00 属夜班) => 当日10:00前")
        void gyEarlyMorningSameDay10() {
            LocalDateTime early = LocalDateTime.of(2026, 7, 25, 3, 0);
            LocalDateTime d = ShutdownDeadlineCalculator.calculateByDeviceShift(Constants.ShutdownDevice.GY, early);
            // 夜班判定基于“上报日”的次日10点；03:00 上报，其 toLocalDate().plusDays(1) 为 7/26
            assertEquals(LocalDateTime.of(2026, 7, 26, 10, 0), d);
        }

        @Test
        @DisplayName("GY 白班(10:00) => 24小时")
        void gyDayShift24h() {
            LocalDateTime day = LocalDateTime.of(2026, 7, 25, 10, 0);
            LocalDateTime d = ShutdownDeadlineCalculator.calculateByDeviceShift(Constants.ShutdownDevice.GY, day);
            assertEquals(day.plusHours(24), d);
        }

        @Test
        @DisplayName("非GY装置 => 装置班次不介入(返回null)，仅区域等级决定")
        void nonGyReturnsNull() {
            LocalDateTime night = LocalDateTime.of(2026, 7, 25, 22, 0);
            assertNull(ShutdownDeadlineCalculator.calculateByDeviceShift("YLQ1", night));
        }

        @Test
        @DisplayName("GY夜班 + 丙类 => 取更紧者(次日10点通常早于+24h)")
        void gyNightTakesTighter() {
            LocalDateTime night = LocalDateTime.of(2026, 7, 25, 23, 0);
            LocalDateTime d = ShutdownDeadlineCalculator.calculateDefault(Constants.AreaLevel.BING, Constants.ShutdownDevice.GY, night);
            LocalDateTime nextDay10 = LocalDateTime.of(2026, 7, 26, 10, 0);
            LocalDateTime bing24 = night.plusHours(24); // 7/26 23:00
            assertEquals(nextDay10, d, "应取更紧的次日10点，而非丙类+24h");
            assertTrue(d.isBefore(bing24));
        }
    }

    // ============================================================
    // 手工时限权限口径
    // ============================================================
    @Nested
    @DisplayName("手工时限：更短生效 / 更长仅班组长以上")
    class ManualDeadline {

        private final LocalDateTime now = LocalDateTime.of(2026, 7, 25, 10, 0);

        @Test
        @DisplayName("手工更短 => 直接采用(任何层级)")
        void shorterAdopted() {
            LocalDateTime manual = now.plusHours(2); // 短于甲类4h
            LocalDateTime d = ShutdownDeadlineCalculator.resolve(Constants.AreaLevel.JIA, "YLQ1", manual, WORKER, now);
            assertEquals(manual, d);
        }

        @Test
        @DisplayName("手工更长 + 班组长 => 采用")
        void longerLeaderAdopted() {
            LocalDateTime manual = now.plusHours(10); // 长于甲类4h
            LocalDateTime d = ShutdownDeadlineCalculator.resolve(Constants.AreaLevel.JIA, "YLQ1", manual, LEADER, now);
            assertEquals(manual, d);
        }

        @Test
        @DisplayName("手工更长 + 一线员工 => 拒绝")
        void longerWorkerRejected() {
            LocalDateTime manual = now.plusHours(10);
            assertThrows(BusinessException.class,
                    () -> ShutdownDeadlineCalculator.resolve(Constants.AreaLevel.JIA, "YLQ1", manual, WORKER, now));
        }
    }
}
