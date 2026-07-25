package com.hazard.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hazard.common.BusinessException;
import com.hazard.common.Constants;
import com.hazard.common.ErrorCode;
import com.hazard.common.PageResult;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.dto.HazardSubmitDTO;
import com.hazard.dto.RectifyDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.dto.ReviewDTO;
import com.hazard.entity.*;
import com.hazard.excel.HazardExcelConverter;
import com.hazard.excel.HazardExcelDTO;
import com.hazard.mapper.*;
import com.hazard.service.HazardService;
import com.hazard.service.SubscribeMessageService;
import com.hazard.util.UserContext;
import com.hazard.vo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.OutputStream;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 隐患管理服务实现类
 * 在原有流程上扩展停工窗口联动闭环能力, 不破坏普通隐患流程
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HazardServiceImpl implements HazardService {

    private final HazardMapper hazardMapper;
    private final HazardImageMapper hazardImageMapper;
    private final HazardRegulationMapper hazardRegulationMapper;
    private final HazardLogMapper hazardLogMapper;
    private final HazardSequenceMapper hazardSequenceMapper;
    private final HazardFollowupMapper hazardFollowupMapper;
    private final UserMapper userMapper;
    private final SubscribeMessageService subscribeMessageService;
    private final HazardExcelConverter excelConverter;
    private final ApprovalRecordMapper approvalRecordMapper;
    private final ApprovalConfigMapper approvalConfigMapper;
    private final FactoryAreaMapper factoryAreaMapper;
    private final HazardTypeMapper hazardTypeMapper;

    private static final int MAX_LEVEL = 5;

    /** 停工窗口编号格式: JG-装置简称-YYYYMMDD-NN */
    private static final Pattern WINDOW_NO_PATTERN = Pattern.compile("^JG-(YLQ1|YLQ2|FCT|GY)-\\d{8}-\\d{2}$");
    /** 公用工程夜班判定: 22:00(含)-次日06:00(不含) */
    private static final LocalTime NIGHT_START = LocalTime.of(22, 0);
    private static final LocalTime NIGHT_END = LocalTime.of(6, 0);
    /** 复核不通过累计窗口: 48小时 */
    private static final long RECHECK_FAIL_WINDOW_HOURS = 48L;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final Set<String> VALID_DEVICES = Set.of(
            Constants.ShutdownDevice.YLQ1,
            Constants.ShutdownDevice.YLQ2,
            Constants.ShutdownDevice.FCT,
            Constants.ShutdownDevice.GY
    );
    private static final Set<String> VALID_AREA_LEVELS = Set.of(
            Constants.AreaLevel.A, Constants.AreaLevel.B, Constants.AreaLevel.C
    );
    private static final Set<String> VALID_CATEGORIES = Set.of(
            Constants.ShutdownCategory.HOT_WORK,
            Constants.ShutdownCategory.TEMP_ELEC,
            Constants.ShutdownCategory.BLIND_PLATE,
            Constants.ShutdownCategory.CONFINED_SPACE
    );

    // ==================== 提交(上报) ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submit(HazardSubmitDTO dto) {
        Long userId = UserContext.getUserId();
        log.info("用户[{}]提交隐患 shutdown={}", userId, dto.getShutdown());

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        boolean isShutdown = Boolean.TRUE.equals(dto.getShutdown());

        // 停工窗口场景: 校验 + 尝试合并
        if (isShutdown) {
            return submitShutdown(dto, user);
        }

        // 原流程
        Hazard hazard = new Hazard();
        hazard.setHazardNo(generateHazardNo());
        hazard.setReporterId(userId);
        hazard.setDescription(dto.getDescription());
        hazard.setAiAnalysis(dto.getAiAnalysis());
        hazard.setStatus(Constants.HazardStatus.PENDING);
        hazard.setCurrentLevel(user.getLevel());
        hazard.setShutdownFlag(0);
        hazard.setCreateTime(LocalDateTime.now());
        hazard.setUpdateTime(LocalDateTime.now());

        hazardMapper.insert(hazard);
        Long hazardId = hazard.getId();

        if (dto.getImageUrls() != null) {
            saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.REPORT);
        }
        if (dto.getRegulationIds() != null) {
            saveHazardRegulations(hazardId, dto.getRegulationIds());
        }

        saveHazardLog(hazardId, userId, Constants.LogAction.CREATE, "上报隐患", null);
        return hazardId;
    }

    /**
     * 停工窗口上报: 校验窗口/分类/区域/点位, 计算高风险与整改时限, 按合并键挂接到主记录或新建主记录
     */
    private Long submitShutdown(HazardSubmitDTO dto, User user) {
        Long userId = user.getId();
        validateShutdownFields(dto, user);

        LocalDateTime now = LocalDateTime.now();
        String windowNo = dto.getWindowNo();
        String deviceCode = dto.getDeviceCode();
        String areaLevel = dto.getAreaLevel();
        String category = dto.getShutdownCategory();
        String dateKey = now.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String mergeKey = buildMergeKey(windowNo, dateKey, deviceCode, dto.getCheckPoint(), category);

        // 合并判断
        Hazard existing = hazardMapper.findMergeCandidate(mergeKey, dateKey);
        if (existing != null) {
            // 已有主记录且未闭环 -> 挂到跟进列表
            saveFollowup(existing.getId(), windowNo, userId, now, dto);
            saveHazardLog(existing.getId(), userId, Constants.LogAction.FOLLOWUP,
                    "跟进上报合并到主记录: " + dto.getDescription(), null);
            return existing.getId();
        }

        // 新建主记录
        Hazard hazard = new Hazard();
        hazard.setHazardNo(generateHazardNo());
        hazard.setReporterId(userId);
        hazard.setDescription(dto.getDescription());
        hazard.setAiAnalysis(dto.getAiAnalysis());
        hazard.setStatus(Constants.HazardStatus.PENDING);
        hazard.setCurrentLevel(user.getLevel());
        hazard.setShutdownFlag(1);
        hazard.setWindowNo(windowNo);
        hazard.setDeviceCode(deviceCode);
        hazard.setAreaLevel(areaLevel);
        hazard.setCheckPoint(dto.getCheckPoint());
        hazard.setShutdownCategory(category);
        hazard.setParentHazardId(0L);
        hazard.setMergeKey(mergeKey);
        hazard.setHighRisk(0);
        hazard.setKeyTrack(0);
        hazard.setRecheckFailCount(0);
        hazard.setReviewFailCount(0);

        // 高风险默认判定
        if (Constants.ShutdownCategory.isHighRiskByDefaultInClassA(category)
                && Constants.AreaLevel.A.equals(areaLevel)) {
            hazard.setHighRisk(1);
        }

        // 整改时限
        // 权威规则: 前端传来的 manualDeadline 仅当与 autoDeadline 不一致时才视为"手工指定";
        // 若相等(用户未改)则按默认时限落库, manualDeadline=0, 以保证"默认/手工"口径一致。
        // 比对按分钟截断, 避免毫秒级抖动导致误判。
        LocalDateTime autoDeadline = calcAutoDeadline(deviceCode, areaLevel, now);
        LocalDateTime finalDeadline = calcRectifyDeadline(dto, deviceCode, areaLevel, now);
        boolean sameMinute = dto.getManualDeadline() != null
                && dto.getManualDeadline().truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
                    .isEqual(autoDeadline.truncatedTo(java.time.temporal.ChronoUnit.MINUTES));
        boolean isManual = dto.getManualDeadline() != null && !sameMinute;
        hazard.setRectifyDeadline(finalDeadline);
        hazard.setManualDeadline(isManual ? 1 : 0);
        hazard.setIsOverdue(0);
        hazard.setRecheckStatus(Constants.RecheckStatus.NONE);

        hazard.setCreateTime(now);
        hazard.setUpdateTime(now);
        hazardMapper.insert(hazard);

        Long hazardId = hazard.getId();

        if (dto.getImageUrls() != null) {
            saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.REPORT);
        }
        if (dto.getRegulationIds() != null) {
            saveHazardRegulations(hazardId, dto.getRegulationIds());
        }

        saveHazardLog(hazardId, userId, Constants.LogAction.CREATE,
                "停工窗口上报[" + Constants.ShutdownCategory.getCategoryName(category) + "]", null);

        return hazardId;
    }

    private void validateShutdownFields(HazardSubmitDTO dto, User user) {
        if (dto.getWindowNo() == null || !WINDOW_NO_PATTERN.matcher(dto.getWindowNo()).matches()) {
            throw BusinessException.of(ErrorCode.WINDOW_NO_INVALID);
        }
        if (dto.getDeviceCode() == null || !VALID_DEVICES.contains(dto.getDeviceCode())) {
            throw BusinessException.of(ErrorCode.WINDOW_DEVICE_INVALID);
        }
        if (dto.getAreaLevel() == null || !VALID_AREA_LEVELS.contains(dto.getAreaLevel())) {
            throw BusinessException.of(ErrorCode.WINDOW_AREA_LEVEL_INVALID);
        }
        if (dto.getShutdownCategory() == null || !VALID_CATEGORIES.contains(dto.getShutdownCategory())) {
            throw BusinessException.of(ErrorCode.WINDOW_CATEGORY_INVALID);
        }
        if (dto.getCheckPoint() == null || dto.getCheckPoint().trim().isEmpty()) {
            throw BusinessException.of(ErrorCode.WINDOW_CHECK_POINT_REQUIRED);
        }

        // 手工放宽整改时限需要班组长及以上
        // 注意: 必须与 calcAutoDeadline 比较, 不能用 calcRectifyDeadline(那会返回manual自身, 比较永远为false)
        if (dto.getManualDeadline() != null) {
            LocalDateTime autoDeadline = calcAutoDeadline(dto.getDeviceCode(), dto.getAreaLevel(), LocalDateTime.now());
            if (dto.getManualDeadline().isAfter(autoDeadline)
                    && user.getLevel() < Constants.UserLevel.LEVEL_LEADER) {
                throw BusinessException.of(ErrorCode.WINDOW_DEADLINE_FORBIDDEN);
            }
        }
    }

    private String buildMergeKey(String windowNo, String dateKey, String deviceCode, String checkPoint, String category) {
        return windowNo + "|" + dateKey + "|" + deviceCode + "|" + checkPoint.trim() + "|" + category;
    }

    private void saveFollowup(Long hazardId, String windowNo, Long reporterId, LocalDateTime reportTime, HazardSubmitDTO dto) {
        HazardFollowup f = new HazardFollowup();
        f.setHazardId(hazardId);
        f.setWindowNo(windowNo);
        f.setReporterId(reporterId);
        f.setReportTime(reportTime);
        f.setSupplementDesc(dto.getSupplementDesc() != null ? dto.getSupplementDesc() : dto.getDescription());
        if (dto.getImageUrls() != null && !dto.getImageUrls().isEmpty()) {
            try {
                f.setImageUrls(OBJECT_MAPPER.writeValueAsString(dto.getImageUrls()));
            } catch (Exception e) {
                f.setImageUrls("[]");
            }
        }
        f.setCreateTime(reportTime);
        hazardFollowupMapper.insert(f);
    }

    /**
     * 计算整改时限
     * 1. 手工指定优先(更短取更短; 更长已在 controller/service 入口按权限放行)
     * 2. 公用工程夜班 -> 次日 10:00
     * 3. 甲乙丙区域默认 4/8/24 小时
     */
    private LocalDateTime calcRectifyDeadline(HazardSubmitDTO dto, String deviceCode, String areaLevel, LocalDateTime now) {
        if (dto.getManualDeadline() != null) {
            // 手工更短 -> 取更短; 手工更长 -> 已由权限校验放行
            LocalDateTime auto = calcAutoDeadline(deviceCode, areaLevel, now);
            return dto.getManualDeadline().isBefore(auto) ? dto.getManualDeadline() : dto.getManualDeadline();
        }
        return calcAutoDeadline(deviceCode, areaLevel, now);
    }

    private LocalDateTime calcAutoDeadline(String deviceCode, String areaLevel, LocalDateTime now) {
        // 公用工程夜班特殊规则
        if (Constants.ShutdownDevice.GY.equals(deviceCode) && isNightShift(now.toLocalTime())) {
            LocalDateTime nextDay10 = now.toLocalDate().plusDays(1).atTime(LocalTime.of(10, 0));
            return nextDay10;
        }
        Integer hours = Constants.AreaLevel.defaultDeadlineHours(areaLevel);
        if (hours == null) {
            // 兜底24小时
            hours = 24;
        }
        return now.plusHours(hours);
    }

    private boolean isNightShift(LocalTime time) {
        // 22:00-06:00 视为夜班
        return !time.isBefore(NIGHT_START) || time.isBefore(NIGHT_END);
    }

    // ==================== 推送 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void push(Long hazardId) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (hazard.getStatus() != Constants.HazardStatus.PENDING &&
            hazard.getStatus() != Constants.HazardStatus.PUSHED) {
            throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR);
        }
        if (hazard.getCurrentLevel() >= MAX_LEVEL) {
            throw BusinessException.of(ErrorCode.HAZARD_LEVEL_MAX);
        }

        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);

        boolean isReporter = userId.equals(hazard.getReporterId());
        boolean hasLevelPermission = currentUser.getLevel() >= hazard.getCurrentLevel();
        if (!isReporter && !hasLevelPermission) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION, "您的层级不足，无法推送此隐患");
        }

        int nextLevel = hazard.getCurrentLevel() + 1;
        hazard.setStatus(Constants.HazardStatus.PUSHED);
        hazard.setCurrentLevel(nextLevel);
        hazard.setAssigneeId(null);
        hazard.setUpdateTime(LocalDateTime.now());
        hazardMapper.updateById(hazard);

        saveHazardLog(hazardId, userId, Constants.LogAction.PUSH, "推送到" + nextLevel + "级", null);

        List<User> nextLevelUsers = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .eq(User::getLevel, nextLevel)
                        .eq(User::getStatus, Constants.USER_STATUS_ENABLED)
        );
        for (User u : nextLevelUsers) {
            try {
                subscribeMessageService.sendHazardNotification(
                        u.getOpenid(), hazard.getHazardNo(),
                        "您有新的隐患待处理", hazard.getDescription());
            } catch (Exception e) {
                log.error("发送通知失败", e);
            }
        }
    }

    // ==================== 指派 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long hazardId, Long assigneeId) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (hazard.getStatus() != Constants.HazardStatus.PUSHED &&
            hazard.getStatus() != Constants.HazardStatus.PENDING) {
            throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR);
        }

        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        if (currentUser.getLevel() < hazard.getCurrentLevel()) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                "您的层级(" + currentUser.getLevel() + "级)低于隐患当前处理层级(" + hazard.getCurrentLevel() + "级)，无法指派整改人");
        }

        User assignee = userMapper.selectById(assigneeId);
        if (assignee == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);

        hazard.setAssigneeId(assigneeId);
        hazard.setStatus(Constants.HazardStatus.RECTIFYING);
        hazard.setUpdateTime(LocalDateTime.now());
        refreshOverdueFlag(hazard);
        hazardMapper.updateById(hazard);

        saveHazardLog(hazardId, userId, Constants.LogAction.ASSIGN, "指派给" + assignee.getNickname(), null);

        try {
            subscribeMessageService.sendHazardNotification(
                    assignee.getOpenid(), hazard.getHazardNo(),
                    "您有新的隐患需要整改", hazard.getDescription());
        } catch (Exception e) {
            log.error("发送通知失败", e);
        }
    }

    // ==================== 整改 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rectify(Long hazardId, RectifyDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (hazard.getStatus() != Constants.HazardStatus.RECTIFYING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_RECTIFY);
        }
        if (!userId.equals(hazard.getAssigneeId())) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION);
        }

        boolean isShutdown = isShutdown(hazard);

        hazard.setRectifyDesc(dto.getRectifyDesc());
        hazard.setRectifyTime(LocalDateTime.now());
        hazard.setRectifyUserId(userId);
        hazard.setUpdateTime(LocalDateTime.now());

        if (isShutdown && isHighRisk(hazard)) {
            // 高风险: 整改后 -> 待复核
            hazard.setStatus(Constants.HazardStatus.RECHECKING);
            hazard.setRecheckStatus(Constants.RecheckStatus.PENDING);
        } else {
            // 普通 & 停工非高风险: 整改后 -> 待复查
            hazard.setStatus(Constants.HazardStatus.REVIEWING);
        }
        // 停工窗口: 整改一旦提交即视为整改完成, 永久清除逾期标记(后续驳回回整改也不再算逾期)
        if (isShutdown) {
            hazard.setIsOverdue(0);
        }
        hazardMapper.updateById(hazard);

        // 图片保存
        if (isShutdown) {
            if (dto.getBeforeImageUrls() != null && !dto.getBeforeImageUrls().isEmpty()) {
                saveHazardImages(hazardId, dto.getBeforeImageUrls(), Constants.ImageType.RECTIFY_BEFORE);
            }
            if (dto.getAfterImageUrls() != null && !dto.getAfterImageUrls().isEmpty()) {
                saveHazardImages(hazardId, dto.getAfterImageUrls(), Constants.ImageType.RECTIFY_AFTER);
            }
            // 兜底: 若旧字段 imageUrls 有值, 按整改后处理
            if (dto.getImageUrls() != null && !dto.getImageUrls().isEmpty()
                    && (dto.getAfterImageUrls() == null || dto.getAfterImageUrls().isEmpty())) {
                saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.RECTIFY_AFTER);
            }
        } else {
            if (dto.getImageUrls() != null && !dto.getImageUrls().isEmpty()) {
                saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.RECTIFY);
            }
        }

        saveHazardLog(hazardId, userId, Constants.LogAction.RECTIFY,
                "提交整改: " + dto.getRectifyDesc()
                        + (isShutdown && isHighRisk(hazard) ? "(高风险,进入待复核)" : ""),
                null);
    }

    // ==================== 停工复核 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recheck(Long hazardId, RecheckDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (!isShutdown(hazard)) {
            throw BusinessException.of(ErrorCode.HAZARD_NOT_SHUTDOWN);
        }
        if (hazard.getStatus() != Constants.HazardStatus.RECHECKING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_RECHECK);
        }

        // 复核权限: 班组长(2级)及以上(小程序 & 后台共用), 与"重点跟踪/放宽时限"权限一致
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        if (currentUser.getLevel() < Constants.UserLevel.LEVEL_LEADER) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION, "复核操作需要班组长及以上权限");
        }

        hazard.setRecheckUserId(userId);
        hazard.setRecheckTime(LocalDateTime.now());
        hazard.setUpdateTime(LocalDateTime.now());

        if (dto.getPassed()) {
            // 复核通过 -> 待验收
            hazard.setRecheckStatus(Constants.RecheckStatus.PASSED);
            hazard.setRecheckRemark(dto.getRemark());
            hazard.setStatus(Constants.HazardStatus.ACCEPTING);
            saveHazardLog(hazardId, userId, Constants.LogAction.RECHECK, "复核通过, 进入待验收", dto.getRemark());
        } else {
            if (dto.getRemark() == null || dto.getRemark().trim().length() < 5) {
                throw BusinessException.of(ErrorCode.RECHECK_REASON_REQUIRED);
            }
            // 复核不通过 -> 整改中, 累计次数, 48小时内两次不通过自动重点跟踪
            hazard.setRecheckStatus(Constants.RecheckStatus.FAILED);
            hazard.setRecheckRemark(dto.getRemark());
            hazard.setStatus(Constants.HazardStatus.RECTIFYING);
            // 停工窗口: 保留 rectifyTime/rectifyUserId 作为"整改已提交过"的标记, 用于逾期冻结; 仅清空整改说明要求重填
            hazard.setRectifyDesc(null);

            LocalDateTime now = LocalDateTime.now();
            int failCount = hazard.getRecheckFailCount() == null ? 0 : hazard.getRecheckFailCount();
            LocalDateTime lastFail = hazard.getLastRecheckFailTime();
            if (lastFail != null && Duration.between(lastFail, now).toHours() <= RECHECK_FAIL_WINDOW_HOURS) {
                failCount = failCount + 1;
            } else {
                failCount = 1;
            }
            hazard.setRecheckFailCount(failCount);
            hazard.setLastRecheckFailTime(now);

            if (failCount >= 2 && !isKeyTrack(hazard)) {
                hazard.setKeyTrack(1);
                saveHazardLog(hazardId, userId, Constants.LogAction.KEY_TRACK,
                        "48小时内两次复核不通过, 自动标记为重点跟踪", dto.getRemark());
            }

            saveHazardLog(hazardId, userId, Constants.LogAction.RECHECK, "复核不通过, 退回整改", dto.getRemark());
        }

        hazardMapper.updateById(hazard);
    }

    // ==================== 复查 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long hazardId, ReviewDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (hazard.getStatus() != Constants.HazardStatus.REVIEWING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_REVIEW);
        }

        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        if (currentUser.getLevel() < hazard.getCurrentLevel()) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION, "您的层级不足，无法复查此隐患");
        }

        hazard.setReviewUserId(userId);
        hazard.setReviewTime(LocalDateTime.now());
        hazard.setReviewResult(dto.getPassed() ? 1 : 0);
        hazard.setReviewRemark(dto.getRemark());
        hazard.setUpdateTime(LocalDateTime.now());

        if (dto.getPassed()) {
            hazard.setStatus(Constants.HazardStatus.ACCEPTING);
            // 复查通过: 重置连续复查不通过计数
            if (isShutdown(hazard) && hazard.getReviewFailCount() != null && hazard.getReviewFailCount() > 0) {
                hazard.setReviewFailCount(0);
            }
            saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW, "复查通过", dto.getRemark());
        } else {
            hazard.setStatus(Constants.HazardStatus.RECTIFYING);
            // 清空整改说明要求重填; 停工窗口保留 rectifyTime 作为"整改已提交过"标记以冻结逾期, 普通隐患保持原行为
            hazard.setRectifyDesc(null);
            if (!isShutdown(hazard)) {
                hazard.setRectifyTime(null);
            }

            // 停工窗口特殊规则: 盲板抽堵/受限空间 连续两次复查不通过 -> 升级高风险
            if (isShutdown(hazard)
                    && Constants.ShutdownCategory.isEscalateOnDoubleReviewFail(hazard.getShutdownCategory())
                    && !isHighRisk(hazard)) {
                int failCount = (hazard.getReviewFailCount() == null ? 0 : hazard.getReviewFailCount()) + 1;
                hazard.setReviewFailCount(failCount);
                if (failCount >= 2) {
                    hazard.setHighRisk(1);
                    saveHazardLog(hazardId, userId, Constants.LogAction.KEY_TRACK,
                            "连续两次复查不通过, 自动升级为高风险(下次整改后进入复核)", dto.getRemark());
                }
            }

            saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW, "复查不通过，退回整改", dto.getRemark());
        }

        hazardMapper.updateById(hazard);
    }

    // ==================== 验收 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long hazardId, ReviewDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (hazard.getStatus() != Constants.HazardStatus.ACCEPTING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_ACCEPT);
        }

        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        if (currentUser.getLevel() < 4) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION, "验收操作需要4级及以上用户权限");
        }

        // 高风险停工记录: 必须经过复核且复核通过才能验收
        if (isShutdown(hazard) && isHighRisk(hazard)) {
            if (hazard.getRecheckStatus() == null || hazard.getRecheckStatus() != Constants.RecheckStatus.PASSED) {
                throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR, "高风险记录必须复核通过后才能验收");
            }
        }

        hazard.setAcceptUserId(userId);
        hazard.setAcceptTime(LocalDateTime.now());
        hazard.setAcceptResult(dto.getPassed() ? 1 : 0);
        hazard.setAcceptRemark(dto.getRemark());
        hazard.setUpdateTime(LocalDateTime.now());

        if (dto.getPassed()) {
            hazard.setStatus(Constants.HazardStatus.CLOSED);
            hazard.setIsOverdue(0);
            // 计算闭环时长
            if (hazard.getCreateTime() != null) {
                long hours = Duration.between(hazard.getCreateTime(), LocalDateTime.now()).toHours();
                hazard.setCloseDuration((int) hours);
            }
            saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT, "验收通过，隐患闭环", dto.getRemark());
        } else {
            // 验收不通过 -> 回到 复查/复核?
            // 高风险回到 待复核, 普通回到 待复查
            hazard.setAcceptUserId(null);
            hazard.setAcceptTime(null);
            if (isShutdown(hazard) && isHighRisk(hazard)) {
                hazard.setStatus(Constants.HazardStatus.RECHECKING);
                hazard.setRecheckStatus(Constants.RecheckStatus.PENDING);
                saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT, "验收不通过, 退回复核", dto.getRemark());
            } else {
                hazard.setStatus(Constants.HazardStatus.REVIEWING);
                saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT, "验收不通过，退回复查", dto.getRemark());
            }
        }

        hazardMapper.updateById(hazard);
    }

    // ==================== 详情 ====================

    @Override
    public HazardVO getDetail(Long hazardId) {
        // 详情前先按统一口径刷新该条停工记录的逾期状态并持久化
        Hazard entity = hazardMapper.selectById(hazardId);
        if (entity == null) {
            throw BusinessException.of(ErrorCode.HAZARD_NOT_FOUND);
        }
        if (isShutdown(entity)) {
            refreshOverdueFlag(entity);
            hazardMapper.updateById(entity);
        }
        HazardVO vo = hazardMapper.selectHazardDetail(hazardId);
        if (vo == null) {
            throw BusinessException.of(ErrorCode.HAZARD_NOT_FOUND);
        }
        enrichHazardVO(vo);
        return vo;
    }

    /**
     * 填充VO派生字段: 展示名, 逾期时长, 整改前后图, 跟进列表, 时间线, 记录类型
     */
    private void enrichHazardVO(HazardVO vo) {
        // 展示名
        if (vo.getShutdownFlag() != null && vo.getShutdownFlag() == 1) {
            vo.setDeviceName(Constants.ShutdownDevice.getDeviceName(vo.getDeviceCode()));
            vo.setShutdownCategoryName(Constants.ShutdownCategory.getCategoryName(vo.getShutdownCategory()));
            vo.setRecordType("MAIN");
            vo.setRecordTypeName("主记录");
        } else {
            vo.setRecordType("MAIN");
            vo.setRecordTypeName("普通隐患");
        }

        // 整改时限文本 & 逾期展示(统一口径: isOverdue 已由 refreshOverdue* 按"首次整改前"规则刷新)
        if (vo.getRectifyDeadline() != null) {
            vo.setRectifyDeadlineText(vo.getRectifyDeadline()
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            vo.setDeadlineSourceText(vo.getManualDeadline() != null && vo.getManualDeadline() == 1 ? "手工" : "默认");
            if (vo.getIsOverdue() != null && vo.getIsOverdue() == 1
                    && vo.getStatus() != null && vo.getStatus() != Constants.HazardStatus.CLOSED) {
                long minutes = Duration.between(vo.getRectifyDeadline(), LocalDateTime.now()).toMinutes();
                if (minutes > 0) {
                    vo.setOverdueDurationText(formatDuration(minutes));
                }
            }
        } else {
            vo.setDeadlineSourceText("-");
        }

        // 整改前后图片(从 images 里按 type 拆分)
        if (vo.getImages() != null) {
            Map<Integer, List<HazardImage>> grouped = vo.getImages().stream()
                    .collect(Collectors.groupingBy(img -> img.getType() == null ? 0 : img.getType()));
            vo.setBeforeRectifyImages(grouped.getOrDefault(Constants.ImageType.RECTIFY_BEFORE, Collections.emptyList()));
            vo.setAfterRectifyImages(grouped.getOrDefault(Constants.ImageType.RECTIFY_AFTER, Collections.emptyList()));
        } else {
            vo.setBeforeRectifyImages(Collections.emptyList());
            vo.setAfterRectifyImages(Collections.emptyList());
        }

        // 跟进列表
        if (vo.getShutdownFlag() != null && vo.getShutdownFlag() == 1) {
            List<FollowupVO> followups = hazardFollowupMapper.selectFollowupsByHazardId(vo.getId());
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            for (FollowupVO f : followups) {
                if (f.getReportTime() != null) {
                    f.setReportTimeText(f.getReportTime().format(fmt));
                }
                f.setImageUrlList(parseImageUrls(f.getImageUrls()));
            }
            vo.setFollowups(followups);
            vo.setFollowupCount(followups.size());
        } else {
            vo.setFollowups(Collections.emptyList());
            vo.setFollowupCount(0);
        }

        // 最近一次复核结论
        if (vo.getRecheckStatus() != null) {
            vo.setLastRecheckResultText(switch (vo.getRecheckStatus()) {
                case Constants.RecheckStatus.PENDING -> "待复核";
                case Constants.RecheckStatus.PASSED -> "复核通过";
                case Constants.RecheckStatus.FAILED -> "复核不通过";
                default -> "-";
            });
        } else {
            vo.setLastRecheckResultText("-");
        }

        // 时间线
        vo.setTimeline(buildTimeline(vo.getId()));
    }

    private List<String> parseImageUrls(String json) {
        if (json == null || json.isEmpty()) return Collections.emptyList();
        try {
            return OBJECT_MAPPER.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private String formatDuration(long minutes) {
        if (minutes < 60) return minutes + "分钟";
        long hours = minutes / 60;
        if (hours < 24) return hours + "小时" + (minutes % 60) + "分钟";
        long days = hours / 24;
        return days + "天" + (hours % 24) + "小时";
    }

    private List<TimelineVO> buildTimeline(Long hazardId) {
        List<HazardLog> logs = hazardLogMapper.selectByHazardId(hazardId);
        List<TimelineVO> timeline = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        // 按userId批量查询姓名
        Set<Long> userIds = logs.stream().map(HazardLog::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> nameMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            userMapper.selectBatchIds(userIds).forEach(u -> nameMap.put(u.getId(), u.getNickname()));
        }
        for (HazardLog log : logs) {
            TimelineVO t = new TimelineVO();
            t.setId(log.getId());
            t.setAction(log.getAction());
            t.setActionName(Constants.LogAction.getActionName(log.getAction()));
            t.setUserId(log.getUserId());
            t.setUserName(log.getUserId() != null ? nameMap.get(log.getUserId()) : null);
            t.setContent(log.getContent());
            t.setRemark(log.getRemark());
            t.setCreateTime(log.getCreateTime());
            if (log.getCreateTime() != null) {
                t.setCreateTimeText(log.getCreateTime().format(fmt));
            }
            timeline.add(t);
        }
        return timeline;
    }

    // ==================== 分页查询 ====================

    @Override
    public PageResult<HazardVO> getPage(HazardQueryDTO q) {
        if (q == null) q = new HazardQueryDTO();
        // 查询前先批量刷新逾期标记
        refreshOverdueBatch();
        Page<HazardVO> pageParam = new Page<>(q.getPage() == null ? 1 : q.getPage(),
                q.getSize() == null ? 10 : q.getSize());
        IPage<HazardVO> result = hazardMapper.selectHazardPage(pageParam, q);
        loadImagesForList(result.getRecords());
        result.getRecords().forEach(this::enrichListVO);
        return PageResult.of(result);
    }

    @Override
    public PageResult<HazardVO> getPage(Integer page, Integer size, Integer status, String keyword) {
        HazardQueryDTO q = new HazardQueryDTO();
        q.setPage(page);
        q.setSize(size);
        q.setStatus(status);
        q.setKeyword(keyword);
        return getPage(q);
    }

    /**
     * 列表项的轻量填充(不加载followups/timeline, 避免N+1)
     */
    private void enrichListVO(HazardVO vo) {
        if (vo.getShutdownFlag() != null && vo.getShutdownFlag() == 1) {
            vo.setDeviceName(Constants.ShutdownDevice.getDeviceName(vo.getDeviceCode()));
            vo.setShutdownCategoryName(Constants.ShutdownCategory.getCategoryName(vo.getShutdownCategory()));
            vo.setRecordType("MAIN");
            vo.setRecordTypeName("停工主记录");
            // 时限来源默认/手工
            if (vo.getRectifyDeadline() != null) {
                vo.setDeadlineSourceText(vo.getManualDeadline() != null && vo.getManualDeadline() == 1 ? "手工" : "默认");
            } else {
                vo.setDeadlineSourceText("-");
            }
            // 逾期状态已由 refreshOverdueBatch 按统一口径刷新; 仅在逾期时计算展示时长
            if (vo.getIsOverdue() != null && vo.getIsOverdue() == 1
                    && vo.getRectifyDeadline() != null
                    && (vo.getStatus() == null || vo.getStatus() != Constants.HazardStatus.CLOSED)) {
                long minutes = Duration.between(vo.getRectifyDeadline(), LocalDateTime.now()).toMinutes();
                if (minutes > 0) {
                    vo.setOverdueDurationText(formatDuration(minutes));
                }
            }
            if (vo.getRecheckStatus() != null) {
                vo.setLastRecheckResultText(switch (vo.getRecheckStatus()) {
                    case Constants.RecheckStatus.PENDING -> "待复核";
                    case Constants.RecheckStatus.PASSED -> "复核通过";
                    case Constants.RecheckStatus.FAILED -> "复核不通过";
                    default -> "-";
                });
            } else {
                vo.setLastRecheckResultText("-");
            }
        } else {
            vo.setRecordType("NORMAL");
            vo.setRecordTypeName("普通隐患");
            vo.setFollowupCount(0);
            vo.setLastRecheckResultText("-");
        }
    }

    @Override
    public PageResult<HazardVO> getUserHazards(Long userId, Integer page, Integer size, Integer status) {
        refreshOverdueBatch();
        Page<HazardVO> pageParam = new Page<>(page, size);
        IPage<HazardVO> result = hazardMapper.selectUserHazards(pageParam, userId, status);
        loadImagesForList(result.getRecords());
        result.getRecords().forEach(this::enrichListVO);
        return PageResult.of(result);
    }

    private void loadImagesForList(List<HazardVO> hazardList) {
        if (hazardList == null || hazardList.isEmpty()) return;
        List<Long> hazardIds = hazardList.stream().map(HazardVO::getId).collect(Collectors.toList());
        List<HazardImage> allImages = hazardImageMapper.selectList(
                new LambdaQueryWrapper<HazardImage>()
                        .in(HazardImage::getHazardId, hazardIds)
                        .eq(HazardImage::getType, Constants.ImageType.REPORT)
        );
        Map<Long, List<HazardImage>> imageMap = allImages.stream()
                .collect(Collectors.groupingBy(HazardImage::getHazardId));
        for (HazardVO hazard : hazardList) {
            hazard.setImages(imageMap.getOrDefault(hazard.getId(), Collections.emptyList()));
        }
    }

    // ==================== 统计 ====================

    @Override
    public StatisticsVO getStatistics() {
        StatisticsVO vo = new StatisticsVO();
        vo.setTotal(hazardMapper.selectCount(null).intValue());
        vo.setPending(countByStatus(Constants.HazardStatus.PENDING));
        vo.setPushed(countByStatus(Constants.HazardStatus.PUSHED));
        vo.setRectifying(countByStatus(Constants.HazardStatus.RECTIFYING));
        vo.setReviewing(countByStatus(Constants.HazardStatus.REVIEWING));
        vo.setAccepting(countByStatus(Constants.HazardStatus.ACCEPTING));
        vo.setClosed(countByStatus(Constants.HazardStatus.CLOSED));
        vo.setProcessing(vo.getPushed() + vo.getRectifying() + vo.getReviewing() + vo.getAccepting());
        if (vo.getTotal() > 0) {
            vo.setRectifyRate((double) vo.getClosed() / vo.getTotal() * 100);
        }
        return vo;
    }

    @Override
    public ShutdownStatisticsVO getShutdownStatistics(String windowNo) {
        refreshOverdueBatch();
        ShutdownStatisticsVO vo = hazardMapper.selectShutdownStatistics(windowNo);
        if (vo == null) {
            vo = new ShutdownStatisticsVO();
        }
        vo.setWindowNo(windowNo);

        List<ShutdownStatisticsVO.CategoryCount> byCategory = hazardMapper.selectShutdownByCategory(windowNo);
        for (ShutdownStatisticsVO.CategoryCount c : byCategory) {
            c.setName(Constants.ShutdownCategory.getCategoryName(c.getCode()));
        }
        vo.setByCategory(byCategory);

        List<ShutdownStatisticsVO.CategoryCount> byArea = hazardMapper.selectShutdownByAreaLevel(windowNo);
        for (ShutdownStatisticsVO.CategoryCount c : byArea) {
            c.setName(c.getCode() + "类区域");
        }
        vo.setByAreaLevel(byArea);

        List<ShutdownStatisticsVO.CategoryCount> byDevice = hazardMapper.selectShutdownByDevice(windowNo);
        for (ShutdownStatisticsVO.CategoryCount c : byDevice) {
            c.setName(Constants.ShutdownDevice.getDeviceName(c.getCode()));
        }
        vo.setByDevice(byDevice);

        return vo;
    }

    // ==================== 导出 ====================

    @Override
    public void exportExcel(OutputStream outputStream, HazardQueryDTO q) {
        log.info("导出Excel, q={}", q);
        try {
            if (q == null) q = new HazardQueryDTO();
            // 与列表/统计共用同一套逾期刷新, 保证Excel里"是否逾期/逾期时长"与页面看到的完全一致
            refreshOverdueBatch();
            List<HazardVO> hazardList = hazardMapper.selectHazardList(q);
            // 为审计完整性, 停工记录需要展开跟进; 这里对停工主记录加载跟进列表, 与详情口径一致
            for (HazardVO vo : hazardList) {
                if (vo.getShutdownFlag() != null && vo.getShutdownFlag() == 1) {
                    List<FollowupVO> followups = hazardFollowupMapper.selectFollowupsByHazardId(vo.getId());
                    DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
                    for (FollowupVO f : followups) {
                        if (f.getReportTime() != null) {
                            f.setReportTimeText(f.getReportTime().format(fmt));
                        }
                        f.setImageUrlList(parseImageUrls(f.getImageUrls()));
                    }
                    vo.setFollowups(followups);
                    vo.setFollowupCount(followups.size());
                }
                // 列表项轻量填充(设备名/分类名/时限来源/逾期时长)
                enrichListVO(vo);
            }
            List<HazardExcelDTO> excelDataList = excelConverter.convertList(hazardList);
            EasyExcel.write(outputStream, HazardExcelDTO.class)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .sheet("隐患数据")
                    .doWrite(excelDataList);
            log.info("Excel导出完成, 主记录数: {}, 展开后总行数: {}", hazardList.size(), excelDataList.size());
        } catch (Exception e) {
            log.error("Excel导出失败", e);
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "Excel导出失败");
        }
    }

    @Override
    public void exportExcel(OutputStream outputStream, Integer status, String keyword) {
        HazardQueryDTO q = new HazardQueryDTO();
        q.setStatus(status);
        q.setKeyword(keyword);
        exportExcel(outputStream, q);
    }

    private Hazard getHazardById(Long hazardId) {
        Hazard hazard = hazardMapper.selectById(hazardId);
        if (hazard == null) throw BusinessException.of(ErrorCode.HAZARD_NOT_FOUND);
        return hazard;
    }

    private String generateHazardNo() {
        String dateKey = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        HazardSequence sequence = hazardSequenceMapper.selectOne(
                new LambdaQueryWrapper<HazardSequence>()
                        .eq(HazardSequence::getDateKey, dateKey)
        );
        int currentSeq;
        if (sequence == null) {
            sequence = new HazardSequence();
            sequence.setDateKey(dateKey);
            sequence.setCurrentSeq(1);
            hazardSequenceMapper.insert(sequence);
            currentSeq = 1;
        } else {
            currentSeq = sequence.getCurrentSeq() + 1;
            sequence.setCurrentSeq(currentSeq);
            hazardSequenceMapper.updateById(sequence);
        }
        return String.format("HD%s%04d", dateKey, currentSeq);
    }

    private void saveHazardImages(Long hazardId, List<String> imageUrls, int type) {
        for (String url : imageUrls) {
            HazardImage image = new HazardImage();
            image.setHazardId(hazardId);
            image.setImageUrl(url);
            image.setType(type);
            image.setCreateTime(LocalDateTime.now());
            hazardImageMapper.insert(image);
        }
    }

    private void saveHazardRegulations(Long hazardId, List<Long> regulationIds) {
        for (Long regId : regulationIds) {
            HazardRegulation hr = new HazardRegulation();
            hr.setHazardId(hazardId);
            hr.setRegulationId(regId);
            hazardRegulationMapper.insert(hr);
        }
    }

    private void saveHazardLog(Long hazardId, Long userId, String action, String content, String remark) {
        HazardLog hazardLog = new HazardLog();
        hazardLog.setHazardId(hazardId);
        hazardLog.setUserId(userId);
        hazardLog.setAction(action);
        hazardLog.setContent(content);
        hazardLog.setRemark(remark);
        hazardLog.setCreateTime(LocalDateTime.now());
        hazardLogMapper.insert(hazardLog);
    }

    private int countByStatus(int status) {
        return hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>().eq(Hazard::getStatus, status)
        ).intValue();
    }

    // ==================== 逾期刷新 ====================

    private boolean isShutdown(Hazard h) {
        return h.getShutdownFlag() != null && h.getShutdownFlag() == 1;
    }

    private boolean isHighRisk(Hazard h) {
        return h.getHighRisk() != null && h.getHighRisk() == 1;
    }

    private boolean isKeyTrack(Hazard h) {
        return h.getKeyTrack() != null && h.getKeyTrack() == 1;
    }

    /**
     * 刷新单条隐患的逾期标记(在状态变更时调用)
     * 口径: 停工窗口逾期仅在"整改尚未提交"阶段(待处理/已推送/整改中且 rectify_time 为空)计算;
     *       一旦整改提交(rectify_time 非空)或进入复查/复核/验收/闭环, 永久不再算逾期。
     */
    private void refreshOverdueFlag(Hazard h) {
        if (!isShutdown(h) || h.getRectifyDeadline() == null) return;
        if (!isOverdueActive(h)) {
            h.setIsOverdue(0);
            return;
        }
        boolean overdue = LocalDateTime.now().isAfter(h.getRectifyDeadline());
        h.setIsOverdue(overdue ? 1 : 0);
    }

    /**
     * 逾期是否仍然"活跃": 记录处于待处理/已推送/整改中, 且从未提交过整改(rectify_time 为空)
     */
    private boolean isOverdueActive(Hazard h) {
        if (h.getStatus() == null) return false;
        if (h.getStatus() != Constants.HazardStatus.PENDING
                && h.getStatus() != Constants.HazardStatus.PUSHED
                && h.getStatus() != Constants.HazardStatus.RECTIFYING) {
            return false;
        }
        return h.getRectifyTime() == null;
    }

    /**
     * 批量刷新所有停工窗口未闭环记录的逾期标记(列表/统计前调用, 口径一致)
     */
    private void refreshOverdueBatch() {
        List<Hazard> pending = hazardMapper.selectList(
                new LambdaQueryWrapper<Hazard>()
                        .eq(Hazard::getShutdownFlag, 1)
                        .in(Hazard::getStatus,
                                Constants.HazardStatus.PENDING,
                                Constants.HazardStatus.PUSHED,
                                Constants.HazardStatus.RECTIFYING)
                        .isNull(Hazard::getRectifyTime)
                        .isNotNull(Hazard::getRectifyDeadline)
        );
        LocalDateTime now = LocalDateTime.now();
        for (Hazard h : pending) {
            boolean overdue = now.isAfter(h.getRectifyDeadline());
            int target = overdue ? 1 : 0;
            if (h.getIsOverdue() == null || h.getIsOverdue() != target) {
                h.setIsOverdue(target);
                h.setUpdateTime(now);
                hazardMapper.updateById(h);
            }
        }
        // 对所有"整改已提交但仍被标记为逾期"的停工记录兜底清零(防止历史脏数据)
        List<Hazard> stale = hazardMapper.selectList(
                new LambdaQueryWrapper<Hazard>()
                        .eq(Hazard::getShutdownFlag, 1)
                        .eq(Hazard::getIsOverdue, 1)
                        .and(w -> w.isNotNull(Hazard::getRectifyTime)
                                .or().notIn(Hazard::getStatus,
                                        Constants.HazardStatus.PENDING,
                                        Constants.HazardStatus.PUSHED,
                                        Constants.HazardStatus.RECTIFYING))
        );
        for (Hazard h : stale) {
            h.setIsOverdue(0);
            h.setUpdateTime(LocalDateTime.now());
            hazardMapper.updateById(h);
        }
    }

    // ==================== Dashboard / 批量 / 审批 (保持原能力) ====================

    @Override
    public DashboardStatisticsVO getDashboardStatistics() {
        DashboardStatisticsVO vo = new DashboardStatisticsVO();

        DashboardStatisticsVO.BasicStatistics basic = new DashboardStatisticsVO.BasicStatistics();
        basic.setTotal(hazardMapper.selectCount(null).intValue());
        basic.setPending(countByStatus(Constants.HazardStatus.PENDING));
        basic.setProcessing(
            countByStatus(Constants.HazardStatus.PUSHED) +
            countByStatus(Constants.HazardStatus.RECTIFYING) +
            countByStatus(Constants.HazardStatus.REVIEWING) +
            countByStatus(Constants.HazardStatus.ACCEPTING) +
            countByStatus(Constants.HazardStatus.RECHECKING)
        );
        basic.setClosed(countByStatus(Constants.HazardStatus.CLOSED));

        if (basic.getTotal() > 0) {
            basic.setRectifyRate((double) basic.getClosed() / basic.getTotal() * 100);
        } else {
            basic.setRectifyRate(0.0);
        }

        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime todayEnd = today.plusDays(1).atStartOfDay();

        basic.setTodayNew(hazardMapper.selectCount(
            new LambdaQueryWrapper<Hazard>()
                .ge(Hazard::getCreateTime, todayStart)
                .lt(Hazard::getCreateTime, todayEnd)
        ).intValue());

        basic.setTodayClosed(hazardMapper.selectCount(
            new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                .ge(Hazard::getAcceptTime, todayStart)
                .lt(Hazard::getAcceptTime, todayEnd)
        ).intValue());

        vo.setBasic(basic);

        // 按厂区统计
        List<DashboardStatisticsVO.FactoryAreaStatistics> factoryAreaList = new ArrayList<>();
        List<FactoryArea> allAreas = factoryAreaMapper.selectList(
            new LambdaQueryWrapper<FactoryArea>()
                .eq(FactoryArea::getStatus, 1)
                .orderByAsc(FactoryArea::getSortOrder)
        );
        for (FactoryArea area : allAreas) {
            DashboardStatisticsVO.FactoryAreaStatistics areaStat = new DashboardStatisticsVO.FactoryAreaStatistics();
            areaStat.setFactoryArea(area.getAreaName());
            LambdaQueryWrapper<Hazard> wrapper = new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getFactoryArea, area.getAreaName());
            areaStat.setTotal(hazardMapper.selectCount(wrapper).intValue());
            areaStat.setPending(hazardMapper.selectCount(wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.PENDING)).intValue());
            areaStat.setProcessing(hazardMapper.selectCount(wrapper.clone().in(Hazard::getStatus,
                    Constants.HazardStatus.PUSHED, Constants.HazardStatus.RECTIFYING,
                    Constants.HazardStatus.REVIEWING, Constants.HazardStatus.ACCEPTING,
                    Constants.HazardStatus.RECHECKING)).intValue());
            areaStat.setClosed(hazardMapper.selectCount(wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)).intValue());
            if (areaStat.getTotal() > 0) {
                areaStat.setRate((double) areaStat.getClosed() / areaStat.getTotal() * 100);
            } else {
                areaStat.setRate(0.0);
            }
            factoryAreaList.add(areaStat);
        }
        vo.setFactoryAreaList(factoryAreaList);

        // 按类型
        List<DashboardStatisticsVO.HazardTypeStatistics> hazardTypeList = new ArrayList<>();
        List<HazardType> allTypes = hazardTypeMapper.selectList(
            new LambdaQueryWrapper<HazardType>()
                .eq(HazardType::getStatus, 1)
                .orderByAsc(HazardType::getSortOrder)
        );
        int totalForType = hazardMapper.selectCount(
            new LambdaQueryWrapper<Hazard>().isNotNull(Hazard::getHazardType)
        ).intValue();
        for (HazardType type : allTypes) {
            DashboardStatisticsVO.HazardTypeStatistics typeStat = new DashboardStatisticsVO.HazardTypeStatistics();
            typeStat.setHazardType(type.getTypeName());
            int count = hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>().eq(Hazard::getHazardType, type.getTypeName())
            ).intValue();
            typeStat.setCount(count);
            if (totalForType > 0) {
                typeStat.setPercentage((double) count / totalForType * 100);
            } else {
                typeStat.setPercentage(0.0);
            }
            hazardTypeList.add(typeStat);
        }
        vo.setHazardTypeList(hazardTypeList);

        // 按严重度
        List<DashboardStatisticsVO.SeverityStatistics> severityList = new ArrayList<>();
        int[] severities = {Constants.Severity.GENERAL, Constants.Severity.MAJOR,
                           Constants.Severity.CRITICAL, Constants.Severity.SEVERE};
        for (int sev : severities) {
            DashboardStatisticsVO.SeverityStatistics sevStat = new DashboardStatisticsVO.SeverityStatistics();
            sevStat.setSeverity(sev);
            sevStat.setSeverityName(Constants.Severity.getSeverityName(sev));
            LambdaQueryWrapper<Hazard> wrapper = new LambdaQueryWrapper<Hazard>().eq(Hazard::getSeverity, sev);
            sevStat.setCount(hazardMapper.selectCount(wrapper).intValue());
            sevStat.setPending(hazardMapper.selectCount(wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.PENDING)).intValue());
            sevStat.setClosed(hazardMapper.selectCount(wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)).intValue());
            severityList.add(sevStat);
        }
        vo.setSeverityList(severityList);

        // 闭环时长
        DashboardStatisticsVO.CloseDurationStatistics durationStat = new DashboardStatisticsVO.CloseDurationStatistics();
        List<Hazard> closedHazards = hazardMapper.selectList(
            new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                .isNotNull(Hazard::getCloseDuration)
        );
        if (!closedHazards.isEmpty()) {
            double avgDuration = closedHazards.stream().mapToInt(Hazard::getCloseDuration).average().orElse(0.0);
            durationStat.setAvgDuration(Math.round(avgDuration * 10.0) / 10.0);
            int within24h = 0, within72h = 0, over72h = 0;
            for (Hazard h : closedHazards) {
                int d = h.getCloseDuration();
                if (d <= 24) within24h++;
                else if (d <= 72) within72h++;
                else over72h++;
            }
            durationStat.setWithin24h(within24h);
            durationStat.setWithin72h(within72h);
            durationStat.setOver72h(over72h);
            List<DashboardStatisticsVO.DurationRange> ranges = new ArrayList<>();
            int totalClosed = closedHazards.size();
            ranges.add(buildRange("0-24小时", within24h, totalClosed));
            ranges.add(buildRange("24-72小时", within72h, totalClosed));
            ranges.add(buildRange("72小时以上", over72h, totalClosed));
            durationStat.setRanges(ranges);
        } else {
            durationStat.setAvgDuration(0.0);
            durationStat.setWithin24h(0);
            durationStat.setWithin72h(0);
            durationStat.setOver72h(0);
            durationStat.setRanges(new ArrayList<>());
        }
        vo.setCloseDuration(durationStat);

        // 7天趋势
        List<DashboardStatisticsVO.TrendStatistics> trendList = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = date.plusDays(1).atStartOfDay();
            DashboardStatisticsVO.TrendStatistics trend = new DashboardStatisticsVO.TrendStatistics();
            trend.setDate(date.format(DateTimeFormatter.ofPattern("MM-dd")));
            trend.setNewCount(hazardMapper.selectCount(new LambdaQueryWrapper<Hazard>()
                    .ge(Hazard::getCreateTime, start).lt(Hazard::getCreateTime, end)).intValue());
            trend.setClosedCount(hazardMapper.selectCount(new LambdaQueryWrapper<Hazard>()
                    .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                    .ge(Hazard::getAcceptTime, start).lt(Hazard::getAcceptTime, end)).intValue());
            trendList.add(trend);
        }
        vo.setTrendList(trendList);
        return vo;
    }

    private DashboardStatisticsVO.DurationRange buildRange(String range, int count, int total) {
        DashboardStatisticsVO.DurationRange r = new DashboardStatisticsVO.DurationRange();
        r.setRange(range);
        r.setCount(count);
        r.setPercentage(total > 0 ? (double) count / total * 100 : 0.0);
        return r;
    }

    @Override
    public void batchExportExcel(OutputStream outputStream, List<Long> hazardIds) {
        log.info("批量导出Excel, hazardIds: {}", hazardIds);
        try {
            HazardQueryDTO q = new HazardQueryDTO();
            List<HazardVO> hazardList = hazardMapper.selectHazardList(q);
            List<HazardVO> filteredList = hazardList.stream()
                .filter(h -> hazardIds.contains(h.getId()))
                .collect(Collectors.toList());
            filteredList.forEach(this::enrichListVO);
            List<HazardExcelDTO> excelDataList = excelConverter.convertList(filteredList);
            EasyExcel.write(outputStream, HazardExcelDTO.class)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .sheet("隐患数据")
                    .doWrite(excelDataList);
        } catch (Exception e) {
            log.error("批量Excel导出失败", e);
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "Excel导出失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchAssign(List<Long> hazardIds, Long assigneeId) {
        Long userId = UserContext.getUserId();
        User assignee = userMapper.selectById(assigneeId);
        if (assignee == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);

        for (Long hazardId : hazardIds) {
            Hazard hazard = getHazardById(hazardId);
            if (hazard.getStatus() != Constants.HazardStatus.PUSHED &&
                hazard.getStatus() != Constants.HazardStatus.PENDING) {
                log.warn("隐患[{}]状态不适合指派，跳过", hazardId);
                continue;
            }
            if (currentUser.getLevel() < hazard.getCurrentLevel()) {
                log.warn("用户层级不足，无法指派隐患[{}]", hazardId);
                continue;
            }
            hazard.setAssigneeId(assigneeId);
            hazard.setStatus(Constants.HazardStatus.RECTIFYING);
            refreshOverdueFlag(hazard);
            hazard.setUpdateTime(LocalDateTime.now());
            hazardMapper.updateById(hazard);
            saveHazardLog(hazardId, userId, Constants.LogAction.ASSIGN, "批量指派给" + assignee.getNickname(), null);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitApproval(Long hazardId) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);
        Integer severity = hazard.getSeverity();
        if (severity == null || severity <= Constants.Severity.GENERAL) {
            hazard.setApprovalStatus(Constants.ApprovalStatus.NONE);
            hazard.setApprovalLevel(0);
            hazardMapper.updateById(hazard);
            return;
        }
        List<ApprovalConfig> configs = approvalConfigMapper.selectList(
            new LambdaQueryWrapper<ApprovalConfig>()
                .eq(ApprovalConfig::getSeverity, severity)
                .eq(ApprovalConfig::getStatus, 1)
                .orderByAsc(ApprovalConfig::getSortOrder)
        );
        if (configs.isEmpty()) {
            hazard.setApprovalStatus(Constants.ApprovalStatus.NONE);
            hazard.setApprovalLevel(0);
            hazardMapper.updateById(hazard);
            return;
        }
        hazard.setApprovalStatus(Constants.ApprovalStatus.PENDING);
        hazard.setApprovalLevel(1);
        hazard.setUpdateTime(LocalDateTime.now());
        hazardMapper.updateById(hazard);
        saveHazardLog(hazardId, userId, Constants.LogAction.CREATE,
                "提交审批，严重度: " + Constants.Severity.getSeverityName(severity), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long hazardId, Boolean passed, String remark) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);
        if (hazard.getApprovalStatus() == null ||
            hazard.getApprovalStatus() == Constants.ApprovalStatus.NONE ||
            hazard.getApprovalStatus() == Constants.ApprovalStatus.APPROVED ||
            hazard.getApprovalStatus() == Constants.ApprovalStatus.REJECTED) {
            throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR, "该隐患无需审批或已完成审批");
        }
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        Integer severity = hazard.getSeverity();
        Integer currentApprovalLevel = hazard.getApprovalLevel();

        ApprovalConfig currentConfig = approvalConfigMapper.selectOne(
            new LambdaQueryWrapper<ApprovalConfig>()
                .eq(ApprovalConfig::getSeverity, severity)
                .eq(ApprovalConfig::getApprovalLevel, currentApprovalLevel)
                .eq(ApprovalConfig::getStatus, 1)
        );
        if (currentConfig == null) throw BusinessException.of(ErrorCode.OPERATION_FAILED, "审批配置不存在");
        if (currentUser.getLevel() < currentConfig.getRequiredLevel()) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                "您的层级不足，需要" + currentConfig.getLevelName() + "及以上权限");
        }

        ApprovalRecord record = new ApprovalRecord();
        record.setHazardId(hazardId);
        record.setApprovalLevel(currentApprovalLevel);
        record.setApproverId(userId);
        record.setApproverName(currentUser.getNickname());
        record.setApprovalResult(passed ? Constants.ApprovalResult.APPROVED : Constants.ApprovalResult.REJECTED);
        record.setApprovalRemark(remark);
        record.setApprovalTime(LocalDateTime.now());
        approvalRecordMapper.insert(record);

        if (passed) {
            List<ApprovalConfig> allConfigs = approvalConfigMapper.selectList(
                new LambdaQueryWrapper<ApprovalConfig>()
                    .eq(ApprovalConfig::getSeverity, severity)
                    .eq(ApprovalConfig::getStatus, 1)
                    .orderByAsc(ApprovalConfig::getSortOrder)
            );
            int nextLevel = currentApprovalLevel + 1;
            boolean hasNextLevel = allConfigs.stream().anyMatch(c -> c.getApprovalLevel() == nextLevel);
            if (hasNextLevel) {
                hazard.setApprovalStatus(Constants.ApprovalStatus.PROCESSING);
                hazard.setApprovalLevel(nextLevel);
                saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW,
                        "第" + currentApprovalLevel + "级审批通过，进入下一级审批", remark);
            } else {
                hazard.setApprovalStatus(Constants.ApprovalStatus.APPROVED);
                saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT, "审批全部通过", remark);
            }
        } else {
            hazard.setApprovalStatus(Constants.ApprovalStatus.REJECTED);
            saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW, "审批驳回", remark);
        }

        hazard.setUpdateTime(LocalDateTime.now());
        hazardMapper.updateById(hazard);
    }

    @Override
    public List<ApprovalRecordVO> getApprovalRecords(Long hazardId) {
        List<ApprovalRecord> records = approvalRecordMapper.selectList(
            new LambdaQueryWrapper<ApprovalRecord>()
                .eq(ApprovalRecord::getHazardId, hazardId)
                .orderByAsc(ApprovalRecord::getApprovalLevel, ApprovalRecord::getApprovalTime)
        );
        return records.stream().map(r -> {
            ApprovalRecordVO vo = new ApprovalRecordVO();
            vo.setId(r.getId());
            vo.setHazardId(r.getHazardId());
            vo.setApprovalLevel(r.getApprovalLevel());
            vo.setApproverId(r.getApproverId());
            vo.setApproverName(r.getApproverName());
            vo.setApprovalResult(r.getApprovalResult());
            vo.setApprovalResultName(Constants.ApprovalResult.getResultName(r.getApprovalResult()));
            vo.setApprovalRemark(r.getApprovalRemark());
            vo.setApprovalTime(r.getApprovalTime());
            vo.setCreateTime(r.getCreateTime());
            return vo;
        }).collect(Collectors.toList());
    }
}
