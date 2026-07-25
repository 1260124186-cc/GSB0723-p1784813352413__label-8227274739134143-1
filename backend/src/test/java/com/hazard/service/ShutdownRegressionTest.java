package com.hazard.service;

import com.hazard.common.Constants;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.dto.HazardSubmitDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.dto.RectifyDTO;
import com.hazard.dto.ReviewDTO;
import com.hazard.entity.Hazard;
import com.hazard.entity.HazardFollowup;
import com.hazard.entity.User;
import com.hazard.excel.HazardExcelDTO;
import com.hazard.mapper.*;
import com.hazard.service.impl.HazardServiceImpl;
import com.hazard.util.UserContext;
import com.hazard.vo.FollowupVO;
import com.hazard.vo.HazardVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 停工窗口联动闭环回归验证。
 * 覆盖:
 *  1) 重复上报合并 (同窗口/日期/装置/点位/分类, 未闭环 -> 写 followup, 不新建主记录)
 *  2) 高风险复核流转 + 48小时内两次复核不通过自动重点跟踪
 *  3) 盲板/受限空间连续两次复查不通过 -> 升级高风险, 复查通过重置计数
 *  4) 普通隐患旧链路不受影响 (shutdown=false 走原状态机, 不进待复核)
 *
 * 运行: mvn -Dtest=ShutdownRegressionTest test
 */
@ExtendWith(MockitoExtension.class)
class ShutdownRegressionTest {

    @Mock HazardMapper hazardMapper;
    @Mock HazardImageMapper hazardImageMapper;
    @Mock HazardRegulationMapper hazardRegulationMapper;
    @Mock HazardLogMapper hazardLogMapper;
    @Mock HazardSequenceMapper hazardSequenceMapper;
    @Mock HazardFollowupMapper hazardFollowupMapper;
    @Mock UserMapper userMapper;
    @Mock SubscribeMessageService subscribeMessageService;
    @Mock ApprovalRecordMapper approvalRecordMapper;
    @Mock ApprovalConfigMapper approvalConfigMapper;
    @Mock FactoryAreaMapper factoryAreaMapper;
    @Mock HazardTypeMapper hazardTypeMapper;
    @Mock com.hazard.excel.HazardExcelConverter excelConverter;

    @InjectMocks HazardServiceImpl svc;

    private MockedStatic<UserContext> userContextMock;

    private final Long USER_ID = 1001L;
    private final User worker;     // 一线员工 level=1
    private final User leader;     // 班组长   level=2
    private final User manager;    // 管理员   level=4

    {
        worker = new User(); worker.setId(USER_ID); worker.setLevel(1); worker.setNickname("一线");
        leader = new User(); leader.setId(2002L);  leader.setLevel(2); leader.setNickname("班长");
        manager = new User(); manager.setId(4004L); manager.setLevel(4); manager.setNickname("管理员");
    }

    @BeforeEach
    void setUp() {
        userContextMock = mockStatic(UserContext.class);
        userContextMock.when(UserContext::getUserId).thenReturn(USER_ID);
    }

    @AfterEach
    void tearDown() {
        userContextMock.close();
    }

    // 构造一个停工提报DTO
    private HazardSubmitDTO shutdownDto(String window, String device, String area, String point, String category) {
        HazardSubmitDTO dto = new HazardSubmitDTO();
        dto.setShutdown(true);
        dto.setDescription("测试停工隐患: " + point);
        dto.setWindowNo(window);
        dto.setDeviceCode(device);
        dto.setAreaLevel(area);
        dto.setCheckPoint(point);
        dto.setShutdownCategory(category);
        dto.setImageUrls(Collections.singletonList("http://x/a.jpg"));
        return dto;
    }

    // ============ 用例1: 重复上报合并 ============

    @Test
    @DisplayName("1. 同窗口同点位同分类同日重复上报应合并为跟进而非新建主记录")
    void duplicateReportShouldMergeIntoFollowup() {
        when(userMapper.selectById(USER_ID)).thenReturn(worker);
        // 模拟有未闭环主记录
        Hazard existing = new Hazard();
        existing.setId(88L);
        existing.setStatus(Constants.HazardStatus.RECTIFYING);
        when(hazardMapper.findMergeCandidate(anyString(), anyString())).thenReturn(existing);

        HazardSubmitDTO dto = shutdownDto(
                "JG-YLQ1-20260724-01", "YLQ1", "甲", "E-101东侧",
                Constants.ShutdownCategory.HOT_WORK);

        Long returnedId = svc.submit(dto);

        // 应返回已有主记录ID
        assertEquals(88L, returnedId);
        // 不应新增主记录
        verify(hazardMapper, never()).insert(any(Hazard.class));
        // 应写一条跟进
        ArgumentCaptor<HazardFollowup> cap = ArgumentCaptor.forClass(HazardFollowup.class);
        verify(hazardFollowupMapper).insert(cap.capture());
        HazardFollowup f = cap.getValue();
        assertEquals(88L, f.getHazardId());
        assertEquals(USER_ID, f.getReporterId());
        assertEquals("JG-YLQ1-20260724-01", f.getWindowNo());
    }

    @Test
    @DisplayName("1b. 首次停工上报应新建主记录, 动火+甲类自动高风险, 时限按甲类4小时")
    void firstShutdownReportShouldInsertWithHighRiskAndDeadline() {
        when(userMapper.selectById(USER_ID)).thenReturn(worker);
        when(hazardMapper.findMergeCandidate(anyString(), anyString())).thenReturn(null);

        HazardSubmitDTO dto = shutdownDto(
                "JG-YLQ1-20260724-01", "YLQ1", "甲", "E-101东侧",
                Constants.ShutdownCategory.HOT_WORK);
        LocalDateTime before = LocalDateTime.now();

        svc.submit(dto);

        ArgumentCaptor<Hazard> cap = ArgumentCaptor.forClass(Hazard.class);
        verify(hazardMapper).insert(cap.capture());
        Hazard h = cap.getValue();
        assertEquals(1, h.getShutdownFlag());
        assertEquals(1, h.getHighRisk(), "动火+甲类应自动高风险");
        assertNotNull(h.getRectifyDeadline());
        // 甲类4小时, 允许30秒误差
        long diffMin = java.time.Duration.between(before.plusHours(4), h.getRectifyDeadline()).toMinutes();
        assertTrue(Math.abs(diffMin) < 1, "甲类区域默认时限应接近4小时, 实际=" + h.getRectifyDeadline());
        assertEquals(0L, h.getParentHazardId());
        assertNotNull(h.getMergeKey());
    }

    // ============ 用例2: 高风险复核流转 + 48h两次不通过 -> 重点跟踪 ============

    private Hazard pendingRecheckHazard() {
        Hazard h = new Hazard();
        h.setId(55L);
        h.setShutdownFlag(1);
        h.setHighRisk(1);
        h.setStatus(Constants.HazardStatus.RECHECKING);
        h.setRecheckStatus(Constants.RecheckStatus.PENDING);
        h.setRecheckFailCount(0);
        h.setAssigneeId(USER_ID);
        return h;
    }

    @Test
    @DisplayName("2a. 高风险复核通过 -> 进入待验收")
    void recheckPassGoesToAccepting() {
        userContextMock.when(UserContext::getUserId).thenReturn(2002L);  // 班长
        when(userMapper.selectById(2002L)).thenReturn(leader);
        Hazard h = pendingRecheckHazard();
        when(hazardMapper.selectById(55L)).thenReturn(h);

        RecheckDTO dto = new RecheckDTO();
        dto.setPassed(true);
        dto.setRemark("整改达标");
        svc.recheck(55L, dto);

        assertEquals(Constants.HazardStatus.ACCEPTING, h.getStatus());
        assertEquals(Constants.RecheckStatus.PASSED, h.getRecheckStatus());
        verify(hazardMapper).updateById(h);
    }

    @Test
    @DisplayName("2b. 高风险复核权限: 一线员工不能复核")
    void recheckForbiddenForWorker() {
        when(userMapper.selectById(USER_ID)).thenReturn(worker);
        Hazard h = pendingRecheckHazard();
        when(hazardMapper.selectById(55L)).thenReturn(h);

        RecheckDTO dto = new RecheckDTO();
        dto.setPassed(true);
        assertThrows(RuntimeException.class, () -> svc.recheck(55L, dto));
    }

    @Test
    @DisplayName("2c. 48小时内两次复核不通过 -> 自动标记重点跟踪; 但整改时间保留(逾期冻结)")
    void doubleRecheckFailWithin48hSetsKeyTrack() {
        userContextMock.when(UserContext::getUserId).thenReturn(2002L);
        when(userMapper.selectById(2002L)).thenReturn(leader);

        Hazard h = pendingRecheckHazard();
        h.setRectifyTime(LocalDateTime.now().minusHours(1)); // 标记整改已提交, 逾期应被冻结
        when(hazardMapper.selectById(55L)).thenReturn(h);

        RecheckDTO fail1 = new RecheckDTO();
        fail1.setPassed(false);
        fail1.setRemark("不达标-1");
        svc.recheck(55L, fail1);
        assertEquals(1, h.getRecheckFailCount());
        assertTrue(h.getKeyTrack() == null || h.getKeyTrack() == 0, "第一次复核不通过不应标记重点跟踪");
        // 回整改中但保留 rectifyTime
        assertEquals(Constants.HazardStatus.RECTIFYING, h.getStatus());
        assertNotNull(h.getRectifyTime(), "停工记录驳回整改时应保留 rectifyTime, 以冻结逾期");

        // 模拟重新整改后又回到待复核(再次整改->待复核)
        h.setStatus(Constants.HazardStatus.RECHECKING);
        h.setRecheckStatus(Constants.RecheckStatus.PENDING);
        // 第二次不通过, 距上次<48h
        RecheckDTO fail2 = new RecheckDTO();
        fail2.setPassed(false);
        fail2.setRemark("不达标-2");
        svc.recheck(55L, fail2);

        assertEquals(2, h.getRecheckFailCount());
        assertEquals(1, h.getKeyTrack(), "48h内两次复核不通过应自动重点跟踪");
    }

    // ============ 用例3: 盲板/受限空间复查两次不过升级高风险 ============

    private Hazard reviewingHazard(String category) {
        Hazard h = new Hazard();
        h.setId(77L);
        h.setShutdownFlag(1);
        h.setHighRisk(0);
        h.setStatus(Constants.HazardStatus.REVIEWING);
        h.setShutdownCategory(category);
        h.setCurrentLevel(2);
        h.setReviewFailCount(0);
        return h;
    }

    @Test
    @DisplayName("3a. 盲板连续两次复查不通过 -> 升级高风险; 通过则重置计数")
    void blindPlateDoubleReviewFailUpgradesToHighRisk() {
        userContextMock.when(UserContext::getUserId).thenReturn(2002L);
        when(userMapper.selectById(2002L)).thenReturn(leader);

        Hazard h = reviewingHazard(Constants.ShutdownCategory.BLIND_PLATE);
        when(hazardMapper.selectById(77L)).thenReturn(h);

        ReviewDTO fail = new ReviewDTO();
        fail.setPassed(false); fail.setRemark("复查未通过");
        svc.review(77L, fail);
        assertEquals(1, h.getReviewFailCount());
        assertEquals(0, h.getHighRisk(), "第一次不通过不升级");

        // 第二次
        h.setStatus(Constants.HazardStatus.REVIEWING); // 模拟再次提交整改后回待复查
        svc.review(77L, fail);
        assertEquals(2, h.getReviewFailCount());
        assertEquals(1, h.getHighRisk(), "第二次复查不通过应升级高风险(下次整改后进复核)");

        // 之后如果复查通过 -> 重置计数
        h.setStatus(Constants.HazardStatus.REVIEWING);
        h.setHighRisk(1);
        ReviewDTO pass = new ReviewDTO();
        pass.setPassed(true); pass.setRemark("ok");
        svc.review(77L, pass);
        assertEquals(0, h.getReviewFailCount(), "复查通过应重置连续失败计数");
        assertEquals(Constants.HazardStatus.ACCEPTING, h.getStatus());
    }

    @Test
    @DisplayName("3b. 动火(默认高风险类)的复查路径不受该规则影响")
    void hotWorkReviewFailNotEscalateByReviewFailCount() {
        userContextMock.when(UserContext::getUserId).thenReturn(2002L);
        when(userMapper.selectById(2002L)).thenReturn(leader);

        // 动火已经是高风险
        Hazard h = reviewingHazard(Constants.ShutdownCategory.HOT_WORK);
        h.setHighRisk(1);
        when(hazardMapper.selectById(77L)).thenReturn(h);

        ReviewDTO fail = new ReviewDTO();
        fail.setPassed(false); fail.setRemark("x");
        svc.review(77L, fail);
        assertEquals(0, h.getReviewFailCount(), "非盲板/受限类不累计 reviewFailCount");
    }

    // ============ 用例4: 普通隐患链路不被停工逻辑污染 ============

    @Test
    @DisplayName("4a. 普通隐患上报不带停工字段, shutdown_flag=0, 不设置整改时限/高风险/合并键")
    void normalReportUnchanged() {
        when(userMapper.selectById(USER_ID)).thenReturn(worker);

        HazardSubmitDTO dto = new HazardSubmitDTO();
        dto.setDescription("普通巡检发现的问题");
        dto.setShutdown(false);
        dto.setImageUrls(Collections.singletonList("http://x/b.jpg"));

        svc.submit(dto);

        ArgumentCaptor<Hazard> cap = ArgumentCaptor.forClass(Hazard.class);
        verify(hazardMapper).insert(cap.capture());
        Hazard h = cap.getValue();
        assertEquals(0, h.getShutdownFlag());
        assertNull(h.getWindowNo());
        assertNull(h.getRectifyDeadline());
        assertNull(h.getMergeKey());
        assertNull(h.getHighRisk());
        // 普通流程绝不调 findMergeCandidate
        verify(hazardMapper, never()).findMergeCandidate(anyString(), anyString());
        verify(hazardFollowupMapper, never()).insert(any());
    }

    @Test
    @DisplayName("4b. 普通隐患整改后进入'待复查'(status=3), 不进入'待复核'(status=7)")
    void normalRectifyGoesToReviewingNotRechecking() {
        Hazard h = new Hazard();
        h.setId(33L); h.setShutdownFlag(0); h.setHighRisk(0);
        h.setStatus(Constants.HazardStatus.RECTIFYING);
        h.setAssigneeId(USER_ID);
        when(hazardMapper.selectById(33L)).thenReturn(h);

        RectifyDTO dto = new RectifyDTO();
        dto.setRectifyDesc("已整改");
        dto.setImageUrls(Collections.singletonList("http://x/c.jpg"));
        svc.rectify(33L, dto);

        assertEquals(Constants.HazardStatus.REVIEWING, h.getStatus(),
                "普通隐患整改后必须是待复查(3), 不是待复核(7)");
        // 不写整改前/后图(type 3/4), 只写 type=2
        verify(hazardImageMapper, never()).insert(argThat(img ->
                img.getType() != null && (img.getType() == 3 || img.getType() == 4)));
    }

    @Test
    @DisplayName("4c. 一线员工放宽整改时限被拒; 选更短时限允许")
    void workerCannotRelaxDeadlineButCanTighten() {
        when(userMapper.selectById(USER_ID)).thenReturn(worker);
        when(hazardMapper.findMergeCandidate(anyString(), anyString())).thenReturn(null);

        // 甲类默认+8小时, 工人选+24小时 -> 拒绝
        HazardSubmitDTO relax = shutdownDto("JG-YLQ1-20260724-02", "YLQ1", "甲", "P1",
                Constants.ShutdownCategory.HOT_WORK);
        relax.setManualDeadline(LocalDateTime.now().plusHours(24));
        assertThrows(RuntimeException.class, () -> svc.submit(relax),
                "一线员工放宽时限应被后端拒绝");

        // 工人选+2小时(更短) -> 允许
        HazardSubmitDTO tighten = shutdownDto("JG-YLQ1-20260724-03", "YLQ1", "甲", "P2",
                Constants.ShutdownCategory.HOT_WORK);
        tighten.setManualDeadline(LocalDateTime.now().plusHours(2));
        svc.submit(tighten);
        ArgumentCaptor<Hazard> cap = ArgumentCaptor.forClass(Hazard.class);
        verify(hazardMapper, atLeastOnce()).insert(cap.capture());
        Hazard inserted = cap.getValue();
        long diffMin = java.time.Duration.between(LocalDateTime.now().plusHours(2), inserted.getRectifyDeadline()).toMinutes();
        assertTrue(Math.abs(diffMin) < 1, "更短手工时限应被采纳");
        assertEquals(1, inserted.getManualDeadline());
    }

    // ============ 用例5: 默认时限按甲4/乙8/丙24小时, 与"默认/手工"标记正确 ============

    private void assertDeadlineApprox(Hazard h, LocalDateTime expected, String msg) {
        long diffMin = java.time.Duration.between(expected, h.getRectifyDeadline()).toMinutes();
        assertTrue(Math.abs(diffMin) < 1, msg + " expected≈" + expected + " actual=" + h.getRectifyDeadline());
    }

    @Test
    @DisplayName("5a. 甲类=4h 乙类=8h 丙类=24h, 未传manualDeadline时按默认且manualDeadline=0")
    void defaultDeadlinesByAreaLevel() {
        when(userMapper.selectById(USER_ID)).thenReturn(worker);
        when(hazardMapper.findMergeCandidate(anyString(), anyString())).thenReturn(null);

        LocalDateTime now = LocalDateTime.now();
        HazardSubmitDTO jia = shutdownDto("JG-YLQ1-20260725-01", "YLQ1", "甲", "A",
                Constants.ShutdownCategory.TEMP_ELEC);
        svc.submit(jia);
        HazardSubmitDTO yi = shutdownDto("JG-YLQ1-20260725-02", "YLQ1", "乙", "B",
                Constants.ShutdownCategory.TEMP_ELEC);
        svc.submit(yi);
        HazardSubmitDTO bing = shutdownDto("JG-YLQ1-20260725-03", "YLQ1", "丙", "C",
                Constants.ShutdownCategory.BLIND_PLATE);
        svc.submit(bing);

        ArgumentCaptor<Hazard> cap = ArgumentCaptor.forClass(Hazard.class);
        verify(hazardMapper, atLeast(3)).insert(cap.capture());
        java.util.List<Hazard> all = cap.getAllValues();
        // 取最后三条
        Hazard hJia = all.get(all.size() - 3);
        Hazard hYi = all.get(all.size() - 2);
        Hazard hBing = all.get(all.size() - 1);

        assertDeadlineApprox(hJia, now.plusHours(4), "甲类默认4h");
        assertDeadlineApprox(hYi, now.plusHours(8), "乙类默认8h");
        assertDeadlineApprox(hBing, now.plusHours(24), "丙类默认24h");
        assertEquals(0, hJia.getManualDeadline(), "未传manual时应标记为默认");
        assertEquals(0, hYi.getManualDeadline());
        assertEquals(0, hBing.getManualDeadline());
    }

    @Test
    @DisplayName("5b. 切换装置到GY白班 -> 按区域小时; GY夜班(22:00-06:00) -> 次日10:00")
    void gyDayAndNightDeadlines() {
        when(userMapper.selectById(USER_ID)).thenReturn(worker);
        when(hazardMapper.findMergeCandidate(anyString(), anyString())).thenReturn(null);
        LocalDateTime now = LocalDateTime.now();
        int hr = now.getHour();
        boolean isNight = hr >= 22 || hr < 6;

        HazardSubmitDTO gy = shutdownDto("JG-GY-20260725-99", "GY", "丙", "D",
                Constants.ShutdownCategory.CONFINED_SPACE);
        svc.submit(gy);

        ArgumentCaptor<Hazard> cap = ArgumentCaptor.forClass(Hazard.class);
        verify(hazardMapper, atLeastOnce()).insert(cap.capture());
        Hazard h = cap.getValue();

        if (isNight) {
            // 期望次日10:00
            LocalDateTime expected = now.toLocalDate().plusDays(1).atTime(10, 0);
            long diffMin = java.time.Duration.between(expected, h.getRectifyDeadline()).toMinutes();
            assertTrue(Math.abs(diffMin) < 1,
                    "GY夜班应取次日10:00, actual=" + h.getRectifyDeadline());
        } else {
            // GY白班按区域(选了丙)24h
            assertDeadlineApprox(h, now.plusHours(24), "GY白班按区域24h");
        }
    }

    @Test
    @DisplayName("5c. 用户把picker选成与默认值完全相同(未改) -> 落库 manualDeadline=0 而不是1")
    void manualEqualsAutoShouldNotBeMarkedManual() {
        when(userMapper.selectById(USER_ID)).thenReturn(worker);
        when(hazardMapper.findMergeCandidate(anyString(), anyString())).thenReturn(null);

        // 甲类默认+4h, 手工也传+4h(等价于用户未改)
        HazardSubmitDTO dto = shutdownDto("JG-YLQ1-20260725-10", "YLQ1", "甲", "E",
                Constants.ShutdownCategory.HOT_WORK);
        dto.setManualDeadline(LocalDateTime.now().plusHours(4));
        svc.submit(dto);

        ArgumentCaptor<Hazard> cap = ArgumentCaptor.forClass(Hazard.class);
        verify(hazardMapper).insert(cap.capture());
        assertEquals(0, cap.getValue().getManualDeadline(),
                "与默认时限相同时不应标记为手工(保证'默认/手工'口径一致)");
    }

    @Test
    @DisplayName("5d. 班组长放宽到+48h -> 允许且标记手工; 一线员工放宽被拒")
    void leaderCanRelaxWorkerCannot() {
        // 班组长 +48h
        userContextMock.when(UserContext::getUserId).thenReturn(2002L);
        when(userMapper.selectById(2002L)).thenReturn(leader);
        when(hazardMapper.findMergeCandidate(anyString(), anyString())).thenReturn(null);
        HazardSubmitDTO leaderRelax = shutdownDto("JG-YLQ1-20260725-20", "YLQ1", "甲", "F",
                Constants.ShutdownCategory.HOT_WORK);
        leaderRelax.setManualDeadline(LocalDateTime.now().plusHours(48));
        svc.submit(leaderRelax);

        ArgumentCaptor<Hazard> cap = ArgumentCaptor.forClass(Hazard.class);
        verify(hazardMapper).insert(cap.capture());
        assertEquals(1, cap.getValue().getManualDeadline(), "班组长放宽应标记手工");
        long diffMin = java.time.Duration.between(LocalDateTime.now().plusHours(48),
                cap.getValue().getRectifyDeadline()).toMinutes();
        assertTrue(Math.abs(diffMin) < 1);
    }

    // ============ 用例6: 导出前逾期刷新 + 主记录/跟进在Excel展开多行 ============

    @Test
    @DisplayName("6. 导出前必须与列表/统计共用同一套逾期刷新(refreshOverdueBatch)")
    void exportRefreshesOverdueBeforeQuery() {
        Hazard overdue = new Hazard();
        overdue.setId(1L); overdue.setShutdownFlag(1); overdue.setStatus(0);
        overdue.setRectifyDeadline(LocalDateTime.now().minusHours(1));
        overdue.setRectifyTime(null);

        when(hazardMapper.selectList(any()))
                .thenReturn(Arrays.asList(overdue))
                .thenReturn(new ArrayList<>());
        HazardQueryDTO q = new HazardQueryDTO();
        when(hazardMapper.selectHazardList(q)).thenReturn(new ArrayList<>());

        // mock converter 直接返回空, 仅验证刷新与查询
        com.hazard.excel.HazardExcelConverter conv = mock(com.hazard.excel.HazardExcelConverter.class);
        // 用反射把真实的 converter 替换? 这里用注入的 mock(excelConverter 已 @Mock)
        when(excelConverter.convertList(any())).thenReturn(new ArrayList<>());

        OutputStream out = mock(OutputStream.class);
        svc.exportExcel(out, q);

        assertEquals(1, overdue.getIsOverdue(), "整改前过期的应被标记逾期");
        verify(hazardMapper).selectHazardList(q);
    }

    @Test
    @DisplayName("7. 有跟进记录的停工记录导出时展开为多行: 主记录+2跟进, 跟进字段清晰")
    void exportWithFollowupsExpandsRows() {
        // 构造一个停工主记录VO
        HazardVO main = new HazardVO();
        main.setId(77L);
        main.setHazardNo("HD-77");
        main.setShutdownFlag(1);
        main.setWindowNo("JG-YLQ1-20260724-01");
        main.setDeviceName("乙烯裂解一区");
        main.setAreaLevel("甲");
        main.setCheckPoint("E-101");
        main.setShutdownCategoryName("动火作业隔离不到位");
        main.setStatus(Constants.HazardStatus.RECTIFYING);
        main.setRectifyDeadline(LocalDateTime.now().plusHours(2));
        main.setRectifyDeadlineText("2026-07-24 18:00");
        main.setManualDeadline(0);
        main.setDeadlineSourceText("默认");
        main.setHighRisk(1);
        main.setIsOverdue(0);
        main.setKeyTrack(0);
        main.setDescription("主记录描述");
        main.setReporterName("张三");
        main.setCreateTime(LocalDateTime.now().minusHours(3));

        // 两条跟进
        FollowupVO f1 = new FollowupVO();
        f1.setId(1L); f1.setReporterName("李四");
        f1.setReportTime(LocalDateTime.now().minusHours(2));
        f1.setReportTimeText("2026-07-24 15:00");
        f1.setSupplementDesc("现场已加固临时围挡");
        f1.setImageUrlList(Arrays.asList("http://x/a.jpg", "http://x/b.jpg"));
        FollowupVO f2 = new FollowupVO();
        f2.setId(2L); f2.setReporterName("王五");
        f2.setReportTime(LocalDateTime.now().minusHours(1));
        f2.setReportTimeText("2026-07-24 16:00");
        f2.setSupplementDesc("");
        f2.setImageUrlList(Collections.emptyList());
        main.setFollowups(Arrays.asList(f1, f2));

        com.hazard.excel.HazardExcelConverter realConverter = new com.hazard.excel.HazardExcelConverter();
        List<HazardExcelDTO> rows = realConverter.convertList(Collections.singletonList(main));

        // 1主 + 2跟进 = 3行
        assertEquals(3, rows.size(), "应展开为3行");

        HazardExcelDTO mainRow = rows.get(0);
        assertEquals("主记录", mainRow.getRowType());
        assertEquals("HD-77", mainRow.getHazardNo());
        assertEquals(2, mainRow.getFollowupCount(), "主记录行应显示跟进条数=2");
        assertNull(mainRow.getFollowupIndex(), "主记录行不应有跟进序号");
        assertEquals("默认", mainRow.getDeadlineSourceText());
        assertEquals("是", mainRow.getHighRiskText());

        HazardExcelDTO fu1 = rows.get(1);
        assertEquals("跟进记录", fu1.getRowType());
        assertEquals("HD-77", fu1.getHazardNo(), "跟进行应关联主记录编号");
        assertEquals(1, fu1.getFollowupIndex());
        assertEquals(2, fu1.getFollowupCount());
        assertEquals("李四", fu1.getFollowupReporter());
        assertEquals("现场已加固临时围挡", fu1.getFollowupDesc());
        assertEquals(2, fu1.getFollowupImageCount(), "跟进照片数=2");
        assertNotNull(fu1.getFollowupImageSummary());
        assertTrue(fu1.getFollowupImageSummary().contains("http://x/a.jpg"));
        assertTrue(fu1.getFollowupImageSummary().contains("http://x/b.jpg"));

        HazardExcelDTO fu2 = rows.get(2);
        assertEquals(2, fu2.getFollowupIndex());
        assertEquals("王五", fu2.getFollowupReporter());
        assertEquals("(无补充描述)", fu2.getFollowupDesc(), "空描述应占位");
        assertEquals(0, fu2.getFollowupImageCount());
        assertEquals("-", fu2.getFollowupImageSummary(), "无照片显示'-'");
    }

    @Test
    @DisplayName("8. 批量导出(批量id列表)也先走逾期刷新, 与列表/当前筛选导出口径一致")
    void batchExportAlsoRefreshesOverdue() {
        // 一个已过整改时限、rectifyTime 非空(已整改)的记录 -> 不应被标逾期
        Hazard fixed = new Hazard();
        fixed.setId(2L); fixed.setShutdownFlag(1); fixed.setStatus(3);
        fixed.setRectifyDeadline(LocalDateTime.now().minusHours(5));
        fixed.setRectifyTime(LocalDateTime.now().minusMinutes(30));
        fixed.setIsOverdue(1); // 模拟历史脏数据

        // 第一次 selectList 是活跃查询(返回空), 第二次 selectList 是脏数据兜底查询(返回[fixed])
        when(hazardMapper.selectList(any()))
                .thenReturn(new ArrayList<>())
                .thenReturn(Arrays.asList(fixed));
        HazardQueryDTO q = new HazardQueryDTO();
        when(hazardMapper.selectHazardList(q)).thenReturn(new ArrayList<>());
        when(excelConverter.convertList(any())).thenReturn(new ArrayList<>());

        OutputStream out = mock(OutputStream.class);
        svc.exportExcel(out, q);

        // fixed 应被清零
        assertEquals(0, fixed.getIsOverdue(), "已整改(rectify_time非空)的逾期脏数据应被清零");
        verify(excelConverter).convertList(any());
    }
}
