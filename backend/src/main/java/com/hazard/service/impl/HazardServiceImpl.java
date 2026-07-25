package com.hazard.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hazard.common.BusinessException;
import com.hazard.common.Constants;
import com.hazard.common.ErrorCode;
import com.hazard.common.PageResult;
import com.hazard.dto.HazardSubmitDTO;
import com.hazard.dto.HazardQueryDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.dto.RectifyDTO;
import com.hazard.dto.ReviewDTO;
import com.hazard.entity.*;
import com.hazard.excel.HazardExcelConverter;
import com.hazard.excel.HazardExcelDTO;
import com.hazard.mapper.*;
import com.hazard.service.HazardService;
import com.hazard.service.ShutdownDeadlineCalculator;
import com.hazard.service.SubscribeMessageService;
import com.hazard.util.UserContext;
import com.hazard.vo.ApprovalRecordVO;
import com.hazard.vo.DashboardStatisticsVO;
import com.hazard.vo.HazardVO;
import com.hazard.vo.HazardLogVO;
import com.hazard.vo.StatisticsVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.OutputStream;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 隐患管理服务实现类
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
    private final UserMapper userMapper;
    private final SubscribeMessageService subscribeMessageService;
    private final HazardExcelConverter excelConverter;
    private final ApprovalRecordMapper approvalRecordMapper;
    private final ApprovalConfigMapper approvalConfigMapper;
    private final FactoryAreaMapper factoryAreaMapper;
    private final HazardTypeMapper hazardTypeMapper;
    private final ShutdownWindowMapper shutdownWindowMapper;
    private final HazardRecheckMapper hazardRecheckMapper;

    private static final int MAX_LEVEL = 5;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submit(HazardSubmitDTO dto) {
        Long userId = UserContext.getUserId();
        log.info("用户[{}]提交隐患", userId);

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        // 非停工窗口：保持原有逻辑不变
        if (dto.getShutdownWindowId() == null) {
            Hazard hazard = new Hazard();
            hazard.setHazardNo(generateHazardNo());
            hazard.setReporterId(userId);
            hazard.setDescription(dto.getDescription());
            hazard.setAiAnalysis(dto.getAiAnalysis());
            hazard.setStatus(Constants.HazardStatus.PENDING);
            hazard.setCurrentLevel(user.getLevel());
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

        // ==================== 停工窗口隐患 ====================
        return submitShutdownHazard(dto, user);
    }

    /**
     * 提交停工窗口隐患：风险判定 + 整改时限 + 待合并判断
     */
    private Long submitShutdownHazard(HazardSubmitDTO dto, User user) {
        Long userId = user.getId();

        ShutdownWindow window = shutdownWindowMapper.selectById(dto.getShutdownWindowId());
        if (window == null) {
            throw BusinessException.of(ErrorCode.SHUTDOWN_WINDOW_NOT_FOUND);
        }
        if (window.getStatus() != null && window.getStatus() == 2) {
            throw BusinessException.of(ErrorCode.SHUTDOWN_WINDOW_INVALID);
        }

        LocalDateTime now = LocalDateTime.now();
        Integer areaLevel = dto.getAreaLevel();
        Integer category = dto.getShutdownCategory();

        // 停工窗口隐患必填校验：区域等级/检查点位/隐患分类缺一不可
        // 否则时限与高风险口径无法准确判定
        if (areaLevel == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "停工窗口隐患必须选择区域等级");
        }
        if (dto.getCheckPoint() == null || dto.getCheckPoint().trim().isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "停工窗口隐患必须填写检查点位");
        }
        if (category == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "停工窗口隐患必须选择隐患分类");
        }

        // 风险判定：前两类(动火隔离/临时用电) + 甲类区域 => 高风险
        int riskLevel = Constants.RiskLevel.NORMAL;
        if (areaLevel == Constants.AreaLevel.JIA
                && (category == Constants.ShutdownCategory.FIRE_ISOLATION
                    || category == Constants.ShutdownCategory.TEMP_ELECTRICITY)) {
            riskLevel = Constants.RiskLevel.HIGH;
        }

        // 整改时限计算(区域等级 + 装置&班次，取更紧者；结合手工时限)
        LocalDateTime deadline = ShutdownDeadlineCalculator.resolve(
                areaLevel, window.getDeviceCode(), dto.getDeadlineTime(), user.getLevel(), now);

        // 待合并判断：同窗口/同日/同装置(窗口即绑定装置)/同点位/同分类的已有主记录
        Hazard mergeTarget = findMergeTarget(window, dto, now);

        Hazard hazard = new Hazard();
        hazard.setHazardNo(generateHazardNo());
        hazard.setReporterId(userId);
        hazard.setDescription(dto.getDescription());
        hazard.setAiAnalysis(dto.getAiAnalysis());
        hazard.setCurrentLevel(user.getLevel());
        hazard.setShutdownWindowId(window.getId());
        hazard.setWindowNo(window.getWindowNo());
        hazard.setAreaLevel(areaLevel);
        hazard.setCheckPoint(dto.getCheckPoint());
        hazard.setShutdownCategory(category);
        hazard.setRiskLevel(riskLevel);
        hazard.setKeyTrack(0);
        hazard.setOverdueFlag(0);
        hazard.setRecheckFailCount(0);
        hazard.setDeadlineTime(deadline);
        hazard.setCreateTime(now);
        hazard.setUpdateTime(now);

        if (mergeTarget != null) {
            // 并入主记录跟进列表
            hazard.setIsFollow(1);
            hazard.setParentId(mergeTarget.getId());
            hazard.setStatus(Constants.HazardStatus.PENDING);
            hazardMapper.insert(hazard);
            Long followId = hazard.getId();

            // 跟进记录保留：上报人、上报时间、补充描述、现场照片
            if (dto.getImageUrls() != null) {
                saveHazardImages(followId, dto.getImageUrls(), Constants.ImageType.REPORT);
            }
            if (dto.getRegulationIds() != null) {
                saveHazardRegulations(followId, dto.getRegulationIds());
            }
            saveHazardLog(followId, userId, Constants.LogAction.CREATE, "上报停工隐患(跟进记录)", null);
            saveHazardLog(mergeTarget.getId(), userId, Constants.LogAction.MERGE,
                    "新增跟进记录，上报人:" + user.getNickname(), null);
            // 返回主记录ID：跟进记录不单独成页，提交人直接落到主记录详情(可见完整跟进链)
            return mergeTarget.getId();
        } else {
            // 新开独立主记录
            hazard.setIsFollow(0);
            hazard.setStatus(Constants.HazardStatus.PENDING);
            hazardMapper.insert(hazard);
            Long hazardId = hazard.getId();

            if (dto.getImageUrls() != null) {
                saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.REPORT);
            }
            if (dto.getRegulationIds() != null) {
                saveHazardRegulations(hazardId, dto.getRegulationIds());
            }
            saveHazardLog(hazardId, userId, Constants.LogAction.CREATE,
                    "上报停工隐患" + (riskLevel == Constants.RiskLevel.HIGH ? "(高风险)" : ""), null);
            return hazardId;
        }
    }

    /**
     * 查找待合并的主记录
     * 匹配条件：同窗口 + 同天 + 同点位 + 同分类 + 主记录(is_follow=0)
     * 合并规则：
     *  - 前一条未验收通过(未闭环) => 并入其跟进列表
     *  - 前一条已验收通过(CLOSED) => 返回null，新开主记录
     */
    private Hazard findMergeTarget(ShutdownWindow window, HazardSubmitDTO dto, LocalDateTime now) {
        LocalDateTime dayStart = now.toLocalDate().atStartOfDay();
        LocalDateTime dayEnd = now.toLocalDate().plusDays(1).atStartOfDay();

        List<Hazard> candidates = hazardMapper.selectList(
                new LambdaQueryWrapper<Hazard>()
                        .eq(Hazard::getShutdownWindowId, window.getId())
                        .eq(Hazard::getIsFollow, 0)
                        .eq(dto.getShutdownCategory() != null, Hazard::getShutdownCategory, dto.getShutdownCategory())
                        .eq(dto.getCheckPoint() != null, Hazard::getCheckPoint, dto.getCheckPoint())
                        .ge(Hazard::getCreateTime, dayStart)
                        .lt(Hazard::getCreateTime, dayEnd)
                        .orderByDesc(Hazard::getCreateTime)
        );

        for (Hazard c : candidates) {
            // 已验收通过(闭环) => 不合并，新开
            if (c.getStatus() != null && c.getStatus() == Constants.HazardStatus.CLOSED) {
                continue;
            }
            // 其余状态(整改中/待复核/待复查/待验收/待处理/已推送)均并入
            return c;
        }
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void push(Long hazardId) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        // 状态检查
        if (hazard.getStatus() != Constants.HazardStatus.PENDING &&
            hazard.getStatus() != Constants.HazardStatus.PUSHED) {
            throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR);
        }

        // 层级检查
        if (hazard.getCurrentLevel() >= MAX_LEVEL) {
            throw BusinessException.of(ErrorCode.HAZARD_LEVEL_MAX);
        }

        // 权限检查：只有上报人或当前层级及以上用户可以推送
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        boolean isReporter = userId.equals(hazard.getReporterId());
        boolean hasLevelPermission = currentUser.getLevel() >= hazard.getCurrentLevel();

        if (!isReporter && !hasLevelPermission) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                "您的层级不足，无法推送此隐患");
        }

        int nextLevel = hazard.getCurrentLevel() + 1;

        hazard.setStatus(Constants.HazardStatus.PUSHED);
        hazard.setCurrentLevel(nextLevel);
        hazard.setAssigneeId(null);
        hazard.setUpdateTime(LocalDateTime.now());
        hazardMapper.updateById(hazard);

        saveHazardLog(hazardId, userId, Constants.LogAction.PUSH,
                "推送到" + nextLevel + "级", null);

        // 通知下一级用户
        List<User> nextLevelUsers = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .eq(User::getLevel, nextLevel)
                        .eq(User::getStatus, Constants.USER_STATUS_ENABLED)
        );

        for (User user : nextLevelUsers) {
            try {
                subscribeMessageService.sendHazardNotification(
                        user.getOpenid(), hazard.getHazardNo(),
                        "您有新的隐患待处理", hazard.getDescription());
            } catch (Exception e) {
                log.error("发送通知失败", e);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long hazardId, Long assigneeId) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        // 状态检查
        if (hazard.getStatus() != Constants.HazardStatus.PUSHED &&
            hazard.getStatus() != Constants.HazardStatus.PENDING) {
            throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR);
        }

        // 权限检查：用户层级必须>=隐患当前层级
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        if (currentUser.getLevel() < hazard.getCurrentLevel()) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                "您的层级(" + currentUser.getLevel() + "级)低于隐患当前处理层级(" + hazard.getCurrentLevel() + "级)，无法指派整改人");
        }

        // 检查被指派人
        User assignee = userMapper.selectById(assigneeId);
        if (assignee == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        hazard.setAssigneeId(assigneeId);
        hazard.setStatus(Constants.HazardStatus.RECTIFYING);
        hazard.setUpdateTime(LocalDateTime.now());
        hazardMapper.updateById(hazard);

        saveHazardLog(hazardId, userId, Constants.LogAction.ASSIGN,
                "指派给" + assignee.getNickname(), null);

        try {
            subscribeMessageService.sendHazardNotification(
                    assignee.getOpenid(), hazard.getHazardNo(),
                    "您有新的隐患需要整改", hazard.getDescription());
        } catch (Exception e) {
            log.error("发送通知失败", e);
        }
    }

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

        hazard.setRectifyDesc(dto.getRectifyDesc());
        hazard.setRectifyTime(LocalDateTime.now());
        hazard.setRectifyUserId(userId);

        // 停工窗口高风险 => 进入待复核(替代复查)；其余(含日常) => 沿用待复查
        boolean isHighRisk = Objects.equals(hazard.getRiskLevel(), Constants.RiskLevel.HIGH);
        if (isHighRisk) {
            hazard.setStatus(Constants.HazardStatus.RECHECKING);
        } else {
            hazard.setStatus(Constants.HazardStatus.REVIEWING);
        }
        hazard.setUpdateTime(LocalDateTime.now());
        hazardMapper.updateById(hazard);

        // 兼容原有整改图片
        if (dto.getImageUrls() != null && !dto.getImageUrls().isEmpty()) {
            saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.RECTIFY);
        }
        // 停工窗口整改前后对比照片(分别区分)
        if (dto.getBeforeImageUrls() != null && !dto.getBeforeImageUrls().isEmpty()) {
            saveHazardImages(hazardId, dto.getBeforeImageUrls(), Constants.ImageType.RECTIFY_BEFORE);
        }
        if (dto.getAfterImageUrls() != null && !dto.getAfterImageUrls().isEmpty()) {
            saveHazardImages(hazardId, dto.getAfterImageUrls(), Constants.ImageType.RECTIFY_AFTER);
        }

        saveHazardLog(hazardId, userId, Constants.LogAction.RECTIFY,
                "提交整改: " + dto.getRectifyDesc(), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long hazardId, ReviewDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        // 状态检查
        if (hazard.getStatus() != Constants.HazardStatus.REVIEWING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_REVIEW);
        }

        // 权限检查：用户层级必须>=隐患当前层级
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        if (currentUser.getLevel() < hazard.getCurrentLevel()) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                "您的层级不足，无法复查此隐患");
        }

        hazard.setReviewUserId(userId);
        hazard.setReviewTime(LocalDateTime.now());
        hazard.setUpdateTime(LocalDateTime.now());

        if (dto.getPassed()) {
            hazard.setStatus(Constants.HazardStatus.ACCEPTING);
            saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW, "复查通过", dto.getRemark());
            hazardMapper.updateById(hazard);
        } else {
            hazard.setStatus(Constants.HazardStatus.RECTIFYING);
            hazard.setRectifyDesc(null);
            hazard.setRectifyTime(null);
            saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW, "复查不通过，退回整改", dto.getRemark());
            // 停工窗口：后两类(盲板/受限空间)连续两次复查不过 => 升级高风险
            maybeUpgradeRiskByReviewFail(hazard, userId);
            hazardMapper.updateById(hazard);
        }
    }

    /**
     * 停工窗口后两类(盲板抽堵/受限空间监护)连续两次复查不过 => 升级高风险
     * 升级后，下一轮整改将进入待复核链路
     */
    private void maybeUpgradeRiskByReviewFail(Hazard hazard, Long userId) {
        if (hazard.getShutdownWindowId() == null) {
            return; // 仅停工窗口隐患适用
        }
        if (Objects.equals(hazard.getRiskLevel(), Constants.RiskLevel.HIGH)) {
            return; // 已是高风险
        }
        Integer category = hazard.getShutdownCategory();
        if (category == null
                || (category != Constants.ShutdownCategory.BLIND_PLATE
                    && category != Constants.ShutdownCategory.CONFINED_SPACE)) {
            return;
        }
        // 统计该记录复查不通过次数(含本次)
        long failCount = hazardLogMapper.selectCount(
                new LambdaQueryWrapper<HazardLog>()
                        .eq(HazardLog::getHazardId, hazard.getId())
                        .eq(HazardLog::getAction, Constants.LogAction.REVIEW)
                        .like(HazardLog::getContent, "复查不通过")
        );
        if (failCount >= 2) {
            hazard.setRiskLevel(Constants.RiskLevel.HIGH);
            saveHazardLog(hazard.getId(), userId, Constants.LogAction.KEY_TRACK,
                    "连续两次复查不通过，升级为高风险，后续整改转入复核链路", null);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long hazardId, ReviewDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        // 状态检查
        if (hazard.getStatus() != Constants.HazardStatus.ACCEPTING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_ACCEPT);
        }

        // 权限检查：验收需要4级及以上用户
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        if (currentUser.getLevel() < 4) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                "验收操作需要4级及以上用户权限");
        }

        hazard.setAcceptUserId(userId);
        hazard.setAcceptTime(LocalDateTime.now());
        hazard.setUpdateTime(LocalDateTime.now());

        if (dto.getPassed()) {
            hazard.setStatus(Constants.HazardStatus.CLOSED);
            saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT, "验收通过，隐患闭环", dto.getRemark());
        } else {
            // 高风险停工隐患退回上一环节(待复核)，其余退回复查
            boolean isHighRisk = Objects.equals(hazard.getRiskLevel(), Constants.RiskLevel.HIGH);
            hazard.setStatus(isHighRisk ? Constants.HazardStatus.RECHECKING : Constants.HazardStatus.REVIEWING);
            hazard.setAcceptUserId(null);
            hazard.setAcceptTime(null);
            saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT,
                    isHighRisk ? "验收不通过，退回复核" : "验收不通过，退回复查", dto.getRemark());
        }

        hazardMapper.updateById(hazard);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recheck(Long hazardId, RecheckDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        // 状态检查：仅待复核可操作
        if (hazard.getStatus() == null || hazard.getStatus() != Constants.HazardStatus.RECHECKING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_RECHECK);
        }

        // 权限检查：班组长及以上(level>=2)可复核(小程序端亦可)
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }
        if (currentUser.getLevel() < Constants.UserLevel.LEVEL_2) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION, "复核需要班组长及以上权限");
        }

        LocalDateTime now = LocalDateTime.now();

        // 记录复核记录
        HazardRecheck record = new HazardRecheck();
        record.setHazardId(hazardId);
        record.setRecheckResult(dto.getPassed() ? 1 : 0);
        record.setReason(dto.getReason());
        record.setRecheckerId(userId);
        record.setRecheckerName(currentUser.getNickname());
        record.setRecheckTime(now);
        hazardRecheckMapper.insert(record);

        hazard.setUpdateTime(now);

        if (dto.getPassed()) {
            hazard.setStatus(Constants.HazardStatus.ACCEPTING);
            saveHazardLog(hazardId, userId, Constants.LogAction.RECHECK, "复核通过，进入待验收", dto.getReason());
            hazardMapper.updateById(hazard);
        } else {
            // 复核不通过：记录原因、回整改中、累计次数+1
            int failCount = (hazard.getRecheckFailCount() == null ? 0 : hazard.getRecheckFailCount()) + 1;
            hazard.setRecheckFailCount(failCount);
            hazard.setStatus(Constants.HazardStatus.RECTIFYING);
            hazard.setRectifyDesc(null);
            hazard.setRectifyTime(null);
            saveHazardLog(hazardId, userId, Constants.LogAction.RECHECK, "复核不通过，退回整改", dto.getReason());

            // 48小时内两次复核不通过 => 重点跟踪
            if (!Objects.equals(hazard.getKeyTrack(), 1)) {
                long failInWindow = hazardRecheckMapper.selectCount(
                        new LambdaQueryWrapper<HazardRecheck>()
                                .eq(HazardRecheck::getHazardId, hazardId)
                                .eq(HazardRecheck::getRecheckResult, 0)
                                .ge(HazardRecheck::getRecheckTime, now.minusHours(48))
                );
                if (failInWindow >= 2) {
                    hazard.setKeyTrack(1);
                    saveHazardLog(hazardId, userId, Constants.LogAction.KEY_TRACK,
                            "48小时内两次复核不通过，标记重点跟踪", null);
                }
            }
            hazardMapper.updateById(hazard);
        }
    }

    @Override
    public HazardVO getDetail(Long hazardId) {
        HazardVO vo = hazardMapper.selectHazardDetail(hazardId);
        if (vo == null) {
            return null;
        }
        enrichShutdownFields(vo);

        // 加载跟进列表(仅主记录)
        if (Objects.equals(vo.getIsFollow(), 0) || vo.getIsFollow() == null) {
            List<HazardVO> follows = hazardMapper.selectFollowList(hazardId);
            for (HazardVO f : follows) {
                enrichShutdownFields(f);
                // 跟进记录携带其现场照片
                f.setImages(hazardImageMapper.selectList(
                        new LambdaQueryWrapper<HazardImage>()
                                .eq(HazardImage::getHazardId, f.getId())
                                .eq(HazardImage::getType, Constants.ImageType.REPORT)
                ));
            }
            vo.setFollows(follows);
        }

        // 加载流转时间线
        vo.setLogs(loadLogs(hazardId));

        // 最近一次复核结论
        HazardRecheck latest = hazardRecheckMapper.selectOne(
                new LambdaQueryWrapper<HazardRecheck>()
                        .eq(HazardRecheck::getHazardId, hazardId)
                        .orderByDesc(HazardRecheck::getRecheckTime)
                        .last("LIMIT 1")
        );
        if (latest != null) {
            vo.setLatestRecheckResult(latest.getRecheckResult() == 1 ? "通过" : "不通过");
        }
        return vo;
    }

    /**
     * 加载流转时间线(复用 HazardLogMapper)
     */
    private List<HazardLogVO> loadLogs(Long hazardId) {
        List<HazardLog> logs = hazardLogMapper.selectByHazardId(hazardId);
        if (logs.isEmpty()) {
            return new ArrayList<>();
        }
        // 批量取操作人昵称
        Set<Long> userIds = logs.stream().map(HazardLog::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> nameMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<User> users = userMapper.selectBatchIds(userIds);
            for (User u : users) {
                nameMap.put(u.getId(), u.getNickname());
            }
        }
        return logs.stream().map(l -> {
            HazardLogVO lv = new HazardLogVO();
            lv.setId(l.getId());
            lv.setHazardId(l.getHazardId());
            lv.setUserId(l.getUserId());
            lv.setUserName(nameMap.get(l.getUserId()));
            lv.setAction(l.getAction());
            lv.setActionName(Constants.LogAction.getActionName(l.getAction()));
            lv.setContent(l.getContent());
            lv.setRemark(l.getRemark());
            lv.setCreateTime(l.getCreateTime());
            return lv;
        }).collect(Collectors.toList());
    }

    /**
     * 填充停工窗口展示字段(名称/逾期实时计算)
     */
    private void enrichShutdownFields(HazardVO vo) {
        if (vo == null) {
            return;
        }
        vo.setAreaLevelName(Constants.AreaLevel.getLevelName(vo.getAreaLevel()));
        vo.setCategoryName(Constants.ShutdownCategory.getCategoryName(vo.getShutdownCategory()));
        vo.setRiskLevelName(Constants.RiskLevel.getRiskLevelName(vo.getRiskLevel()));

        // 逾期实时计算兜底：未闭环 且 已过时限
        boolean overdue = Objects.equals(vo.getOverdueFlag(), 1);
        long overdueHours = 0L;
        if (vo.getDeadlineTime() != null
                && vo.getStatus() != null && vo.getStatus() != Constants.HazardStatus.CLOSED) {
            LocalDateTime now = LocalDateTime.now();
            if (now.isAfter(vo.getDeadlineTime())) {
                overdue = true;
                overdueHours = Duration.between(vo.getDeadlineTime(), now).toHours();
            }
        }
        vo.setOverdue(overdue);
        vo.setOverdueDuration(overdueHours);

        // 停工记录补最近一次复核结论(用于列表/导出口径一致)
        if (vo.getShutdownWindowId() != null && vo.getLatestRecheckResult() == null) {
            HazardRecheck latest = hazardRecheckMapper.selectOne(
                    new LambdaQueryWrapper<HazardRecheck>()
                            .eq(HazardRecheck::getHazardId, vo.getId())
                            .orderByDesc(HazardRecheck::getRecheckTime)
                            .last("LIMIT 1")
            );
            if (latest != null) {
                vo.setLatestRecheckResult(latest.getRecheckResult() == 1 ? "通过" : "不通过");
            }
        }
    }

    @Override
    public PageResult<HazardVO> getPage(Integer page, Integer size, Integer status, String keyword) {
        Page<HazardVO> pageParam = new Page<>(page, size);
        IPage<HazardVO> result = hazardMapper.selectHazardPage(pageParam, status, keyword);
        // 加载每个隐患的图片
        loadImagesForList(result.getRecords());
        result.getRecords().forEach(this::enrichShutdownFields);
        return PageResult.of(result);
    }

    @Override
    public PageResult<HazardVO> getPageByQuery(Integer page, Integer size, HazardQueryDTO query) {
        refreshOverdue();
        Page<HazardVO> pageParam = new Page<>(page, size);
        IPage<HazardVO> result = hazardMapper.selectHazardPageByQuery(pageParam, query);
        loadImagesForList(result.getRecords());
        result.getRecords().forEach(this::enrichShutdownFields);
        return PageResult.of(result);
    }

    @Override
    public PageResult<HazardVO> getUserHazards(Long userId, Integer page, Integer size, Integer status) {
        Page<HazardVO> pageParam = new Page<>(page, size);
        IPage<HazardVO> result = hazardMapper.selectUserHazards(pageParam, userId, status);
        // 加载每个隐患的图片
        loadImagesForList(result.getRecords());
        result.getRecords().forEach(this::enrichShutdownFields);
        return PageResult.of(result);
    }

    /**
     * 刷新逾期标记：未闭环 且 now>deadline 的停工记录置 overdue_flag=1
     */
    private void refreshOverdue() {
        List<Hazard> list = hazardMapper.selectList(
                new LambdaQueryWrapper<Hazard>()
                        .isNotNull(Hazard::getDeadlineTime)
                        .eq(Hazard::getOverdueFlag, 0)
                        .ne(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                        .lt(Hazard::getDeadlineTime, LocalDateTime.now())
        );
        for (Hazard h : list) {
            h.setOverdueFlag(1);
            hazardMapper.updateById(h);
        }
    }

    /**
     * 为列表中的隐患加载图片
     */
    private void loadImagesForList(List<HazardVO> hazardList) {
        if (hazardList == null || hazardList.isEmpty()) {
            return;
        }

        List<Long> hazardIds = hazardList.stream()
                .map(HazardVO::getId)
                .collect(java.util.stream.Collectors.toList());

        // 批量查询所有隐患的上报图片
        List<HazardImage> allImages = hazardImageMapper.selectList(
                new LambdaQueryWrapper<HazardImage>()
                        .in(HazardImage::getHazardId, hazardIds)
                        .eq(HazardImage::getType, Constants.ImageType.REPORT)
        );

        // 按隐患ID分组
        Map<Long, List<HazardImage>> imageMap = allImages.stream()
                .collect(java.util.stream.Collectors.groupingBy(HazardImage::getHazardId));

        // 设置到每个隐患
        for (HazardVO hazard : hazardList) {
            hazard.setImages(imageMap.getOrDefault(hazard.getId(), Collections.emptyList()));
        }
    }

    @Override
    public StatisticsVO getStatistics() {
        StatisticsVO vo = new StatisticsVO();

        // 排除跟进记录(is_follow=1)，保持与列表口径一致
        vo.setTotal(hazardMapper.selectCount(mainRecordWrapper()).intValue());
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

        // ==================== 停工窗口维度统计 ====================
        // 口径：shutdown_window_id 非空 且 is_follow=0
        refreshOverdue();
        StatisticsVO.ShutdownStatistics sd = new StatisticsVO.ShutdownStatistics();
        sd.setTotal(hazardMapper.selectCount(shutdownWrapper()).intValue());
        sd.setRectifying(hazardMapper.selectCount(shutdownWrapper()
                .eq(Hazard::getStatus, Constants.HazardStatus.RECTIFYING)).intValue());
        sd.setRechecking(hazardMapper.selectCount(shutdownWrapper()
                .eq(Hazard::getStatus, Constants.HazardStatus.RECHECKING)).intValue());
        sd.setAccepting(hazardMapper.selectCount(shutdownWrapper()
                .eq(Hazard::getStatus, Constants.HazardStatus.ACCEPTING)).intValue());
        sd.setClosed(hazardMapper.selectCount(shutdownWrapper()
                .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)).intValue());
        sd.setOverdue(hazardMapper.selectCount(shutdownWrapper()
                .eq(Hazard::getOverdueFlag, 1)).intValue());
        sd.setKeyTrack(hazardMapper.selectCount(shutdownWrapper()
                .eq(Hazard::getKeyTrack, 1)).intValue());
        vo.setShutdown(sd);

        return vo;
    }

    /** 主记录查询条件(排除跟进记录) */
    private LambdaQueryWrapper<Hazard> mainRecordWrapper() {
        return new LambdaQueryWrapper<Hazard>().eq(Hazard::getIsFollow, 0);
    }

    /** 停工窗口主记录查询条件 */
    private LambdaQueryWrapper<Hazard> shutdownWrapper() {
        return new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getIsFollow, 0)
                .isNotNull(Hazard::getShutdownWindowId);
    }

    @Override
    public void exportExcel(OutputStream outputStream, Integer status, String keyword) {
        log.info("导出Excel, status: {}, keyword: {}", status, keyword);
        List<HazardVO> hazardList = hazardMapper.selectHazardList(status, keyword);
        writeHazardExcel(outputStream, hazardList);
    }

    @Override
    public void exportExcelByQuery(OutputStream outputStream, HazardQueryDTO query) {
        log.info("导出Excel(停工筛选): {}", query);
        List<HazardVO> hazardList = hazardMapper.selectHazardListByQuery(query);
        writeHazardExcel(outputStream, hazardList);
    }

    /**
     * 统一的隐患 Excel 写出入口
     * 所有导出(普通/停工筛选/批量)都走这里，保证停工字段与逾期口径一致，不会漂移。
     */
    private void writeHazardExcel(OutputStream outputStream, List<HazardVO> hazardList) {
        try {
            // 刷新逾期标记，保证导出的逾期列与列表/统计一致
            refreshOverdue();
            hazardList.forEach(this::enrichShutdownFields);
            List<HazardExcelDTO> excelDataList = excelConverter.convertList(hazardList);

            EasyExcel.write(outputStream, HazardExcelDTO.class)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .sheet("隐患数据")
                    .doWrite(excelDataList);

            log.info("Excel导出完成, 数据量: {}", excelDataList.size());
        } catch (Exception e) {
            log.error("Excel导出失败", e);
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "Excel导出失败");
        }
    }

    private Hazard getHazardById(Long hazardId) {
        Hazard hazard = hazardMapper.selectById(hazardId);
        if (hazard == null) {
            throw BusinessException.of(ErrorCode.HAZARD_NOT_FOUND);
        }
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
                new LambdaQueryWrapper<Hazard>()
                        .eq(Hazard::getIsFollow, 0)
                        .eq(Hazard::getStatus, status)
        ).intValue();
    }

    // ==================== 新增方法实现 ====================

    @Override
    public DashboardStatisticsVO getDashboardStatistics() {
        DashboardStatisticsVO vo = new DashboardStatisticsVO();

        // 1. 基础统计
        DashboardStatisticsVO.BasicStatistics basic = new DashboardStatisticsVO.BasicStatistics();
        basic.setTotal(hazardMapper.selectCount(mainRecordWrapper()).intValue());
        basic.setPending(countByStatus(Constants.HazardStatus.PENDING));
        basic.setProcessing(
            countByStatus(Constants.HazardStatus.PUSHED) +
            countByStatus(Constants.HazardStatus.RECTIFYING) +
            countByStatus(Constants.HazardStatus.REVIEWING) +
            countByStatus(Constants.HazardStatus.ACCEPTING)
        );
        basic.setClosed(countByStatus(Constants.HazardStatus.CLOSED));

        if (basic.getTotal() > 0) {
            basic.setRectifyRate((double) basic.getClosed() / basic.getTotal() * 100);
        } else {
            basic.setRectifyRate(0.0);
        }

        // 今日新增和今日闭环
        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime todayEnd = today.plusDays(1).atStartOfDay();

        basic.setTodayNew(hazardMapper.selectCount(
            mainRecordWrapper()
                .ge(Hazard::getCreateTime, todayStart)
                .lt(Hazard::getCreateTime, todayEnd)
        ).intValue());

        basic.setTodayClosed(hazardMapper.selectCount(
            mainRecordWrapper()
                .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                .ge(Hazard::getAcceptTime, todayStart)
                .lt(Hazard::getAcceptTime, todayEnd)
        ).intValue());

        vo.setBasic(basic);

        // 2. 按厂区统计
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

            areaStat.setPending(hazardMapper.selectCount(
                wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.PENDING)
            ).intValue());

            areaStat.setProcessing(hazardMapper.selectCount(
                wrapper.clone().in(Hazard::getStatus,
                    Constants.HazardStatus.PUSHED,
                    Constants.HazardStatus.RECTIFYING,
                    Constants.HazardStatus.REVIEWING,
                    Constants.HazardStatus.ACCEPTING)
            ).intValue());

            areaStat.setClosed(hazardMapper.selectCount(
                wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
            ).intValue());

            if (areaStat.getTotal() > 0) {
                areaStat.setRate((double) areaStat.getClosed() / areaStat.getTotal() * 100);
            } else {
                areaStat.setRate(0.0);
            }

            factoryAreaList.add(areaStat);
        }
        vo.setFactoryAreaList(factoryAreaList);

        // 3. 按类型统计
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
                new LambdaQueryWrapper<Hazard>()
                    .eq(Hazard::getHazardType, type.getTypeName())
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

        // 4. 按严重度统计
        List<DashboardStatisticsVO.SeverityStatistics> severityList = new ArrayList<>();
        int[] severities = {Constants.Severity.GENERAL, Constants.Severity.MAJOR,
                           Constants.Severity.CRITICAL, Constants.Severity.SEVERE};

        for (int sev : severities) {
            DashboardStatisticsVO.SeverityStatistics sevStat = new DashboardStatisticsVO.SeverityStatistics();
            sevStat.setSeverity(sev);
            sevStat.setSeverityName(Constants.Severity.getSeverityName(sev));

            LambdaQueryWrapper<Hazard> wrapper = new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getSeverity, sev);

            sevStat.setCount(hazardMapper.selectCount(wrapper).intValue());

            sevStat.setPending(hazardMapper.selectCount(
                wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.PENDING)
            ).intValue());

            sevStat.setClosed(hazardMapper.selectCount(
                wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
            ).intValue());

            severityList.add(sevStat);
        }
        vo.setSeverityList(severityList);

        // 5. 闭环时长统计
        DashboardStatisticsVO.CloseDurationStatistics durationStat = new DashboardStatisticsVO.CloseDurationStatistics();

        List<Hazard> closedHazards = hazardMapper.selectList(
            new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                .isNotNull(Hazard::getCloseDuration)
        );

        if (!closedHazards.isEmpty()) {
            double avgDuration = closedHazards.stream()
                .mapToInt(Hazard::getCloseDuration)
                .average()
                .orElse(0.0);
            durationStat.setAvgDuration(Math.round(avgDuration * 10.0) / 10.0);

            int within24h = 0;
            int within72h = 0;
            int over72h = 0;

            for (Hazard h : closedHazards) {
                int duration = h.getCloseDuration();
                if (duration <= 24) {
                    within24h++;
                } else if (duration <= 72) {
                    within72h++;
                } else {
                    over72h++;
                }
            }

            durationStat.setWithin24h(within24h);
            durationStat.setWithin72h(within72h);
            durationStat.setOver72h(over72h);

            // 时长范围分布
            List<DashboardStatisticsVO.DurationRange> ranges = new ArrayList<>();
            int totalClosed = closedHazards.size();

            DashboardStatisticsVO.DurationRange r1 = new DashboardStatisticsVO.DurationRange();
            r1.setRange("0-24小时");
            r1.setCount(within24h);
            r1.setPercentage(totalClosed > 0 ? (double) within24h / totalClosed * 100 : 0.0);
            ranges.add(r1);

            DashboardStatisticsVO.DurationRange r2 = new DashboardStatisticsVO.DurationRange();
            r2.setRange("24-72小时");
            r2.setCount(within72h);
            r2.setPercentage(totalClosed > 0 ? (double) within72h / totalClosed * 100 : 0.0);
            ranges.add(r2);

            DashboardStatisticsVO.DurationRange r3 = new DashboardStatisticsVO.DurationRange();
            r3.setRange("72小时以上");
            r3.setCount(over72h);
            r3.setPercentage(totalClosed > 0 ? (double) over72h / totalClosed * 100 : 0.0);
            ranges.add(r3);

            durationStat.setRanges(ranges);
        } else {
            durationStat.setAvgDuration(0.0);
            durationStat.setWithin24h(0);
            durationStat.setWithin72h(0);
            durationStat.setOver72h(0);
            durationStat.setRanges(new ArrayList<>());
        }
        vo.setCloseDuration(durationStat);

        // 6. 趋势数据（最近7天）
        List<DashboardStatisticsVO.TrendStatistics> trendList = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = date.plusDays(1).atStartOfDay();

            DashboardStatisticsVO.TrendStatistics trend = new DashboardStatisticsVO.TrendStatistics();
            trend.setDate(date.format(DateTimeFormatter.ofPattern("MM-dd")));

            trend.setNewCount(hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>()
                    .ge(Hazard::getCreateTime, start)
                    .lt(Hazard::getCreateTime, end)
            ).intValue());

            trend.setClosedCount(hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>()
                    .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                    .ge(Hazard::getAcceptTime, start)
                    .lt(Hazard::getAcceptTime, end)
            ).intValue());

            trendList.add(trend);
        }
        vo.setTrendList(trendList);

        return vo;
    }

    @Override
    public void batchExportExcel(OutputStream outputStream, List<Long> hazardIds) {
        log.info("批量导出Excel, hazardIds: {}", hazardIds);
        // 与普通导出同源：查主记录列表后按选中ID过滤，再走统一写出(含停工字段与逾期口径)
        List<HazardVO> hazardList = hazardMapper.selectHazardList(null, null);
        List<HazardVO> filteredList = hazardList.stream()
                .filter(h -> hazardIds.contains(h.getId()))
                .collect(Collectors.toList());
        writeHazardExcel(outputStream, filteredList);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchAssign(List<Long> hazardIds, Long assigneeId) {
        Long userId = UserContext.getUserId();
        log.info("批量指派, hazardIds: {}, assigneeId: {}", hazardIds, assigneeId);

        // 检查被指派人
        User assignee = userMapper.selectById(assigneeId);
        if (assignee == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        // 检查当前用户权限
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        for (Long hazardId : hazardIds) {
            Hazard hazard = getHazardById(hazardId);

            // 状态检查
            if (hazard.getStatus() != Constants.HazardStatus.PUSHED &&
                hazard.getStatus() != Constants.HazardStatus.PENDING) {
                log.warn("隐患[{}]状态不适合指派，跳过", hazardId);
                continue;
            }

            // 权限检查
            if (currentUser.getLevel() < hazard.getCurrentLevel()) {
                log.warn("用户层级不足，无法指派隐患[{}]", hazardId);
                continue;
            }

            hazard.setAssigneeId(assigneeId);
            hazard.setStatus(Constants.HazardStatus.RECTIFYING);
            hazard.setUpdateTime(LocalDateTime.now());
            hazardMapper.updateById(hazard);

            saveHazardLog(hazardId, userId, Constants.LogAction.ASSIGN,
                    "批量指派给" + assignee.getNickname(), null);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitApproval(Long hazardId) {
        Long userId = UserContext.getUserId();
        log.info("提交审批, hazardId: {}", hazardId);

        Hazard hazard = getHazardById(hazardId);

        // 检查严重度，确定是否需要审批
        Integer severity = hazard.getSeverity();
        if (severity == null || severity <= Constants.Severity.GENERAL) {
            // 一般隐患无需审批
            hazard.setApprovalStatus(Constants.ApprovalStatus.NONE);
            hazard.setApprovalLevel(0);
            hazardMapper.updateById(hazard);
            return;
        }

        // 查询审批配置
        List<ApprovalConfig> configs = approvalConfigMapper.selectList(
            new LambdaQueryWrapper<ApprovalConfig>()
                .eq(ApprovalConfig::getSeverity, severity)
                .eq(ApprovalConfig::getStatus, 1)
                .orderByAsc(ApprovalConfig::getSortOrder)
        );

        if (configs.isEmpty()) {
            // 没有配置审批流程，无需审批
            hazard.setApprovalStatus(Constants.ApprovalStatus.NONE);
            hazard.setApprovalLevel(0);
            hazardMapper.updateById(hazard);
            return;
        }

        // 设置审批状态为待审批，从第一级开始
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
        log.info("审批, hazardId: {}, passed: {}", hazardId, passed);

        Hazard hazard = getHazardById(hazardId);

        // 检查审批状态
        if (hazard.getApprovalStatus() == null ||
            hazard.getApprovalStatus() == Constants.ApprovalStatus.NONE ||
            hazard.getApprovalStatus() == Constants.ApprovalStatus.APPROVED ||
            hazard.getApprovalStatus() == Constants.ApprovalStatus.REJECTED) {
            throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR, "该隐患无需审批或已完成审批");
        }

        // 获取当前用户
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        // 获取审批配置
        Integer severity = hazard.getSeverity();
        Integer currentApprovalLevel = hazard.getApprovalLevel();

        ApprovalConfig currentConfig = approvalConfigMapper.selectOne(
            new LambdaQueryWrapper<ApprovalConfig>()
                .eq(ApprovalConfig::getSeverity, severity)
                .eq(ApprovalConfig::getApprovalLevel, currentApprovalLevel)
                .eq(ApprovalConfig::getStatus, 1)
        );

        if (currentConfig == null) {
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "审批配置不存在");
        }

        // 检查用户层级权限
        if (currentUser.getLevel() < currentConfig.getRequiredLevel()) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                "您的层级不足，需要" + currentConfig.getLevelName() + "及以上权限");
        }

        // 保存审批记录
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
            // 通过，检查是否还有下一级审批
            List<ApprovalConfig> allConfigs = approvalConfigMapper.selectList(
                new LambdaQueryWrapper<ApprovalConfig>()
                    .eq(ApprovalConfig::getSeverity, severity)
                    .eq(ApprovalConfig::getStatus, 1)
                    .orderByAsc(ApprovalConfig::getSortOrder)
            );

            int nextLevel = currentApprovalLevel + 1;
            boolean hasNextLevel = allConfigs.stream()
                .anyMatch(c -> c.getApprovalLevel() == nextLevel);

            if (hasNextLevel) {
                // 还有下一级审批
                hazard.setApprovalStatus(Constants.ApprovalStatus.PROCESSING);
                hazard.setApprovalLevel(nextLevel);
                saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW,
                        "第" + currentApprovalLevel + "级审批通过，进入下一级审批", remark);
            } else {
                // 所有审批完成
                hazard.setApprovalStatus(Constants.ApprovalStatus.APPROVED);
                saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT,
                        "审批全部通过", remark);
            }
        } else {
            // 驳回
            hazard.setApprovalStatus(Constants.ApprovalStatus.REJECTED);
            saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW,
                    "审批驳回", remark);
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
