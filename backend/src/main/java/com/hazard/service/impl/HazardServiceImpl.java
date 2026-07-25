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
import java.util.stream.Collectors;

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
    private final HazardFollowUpMapper hazardFollowUpMapper;
    private final HazardRecheckMapper hazardRecheckMapper;
    private final HazardMergeRequestMapper mergeRequestMapper;
    private final ObjectMapper objectMapper;

    private static final int MAX_LEVEL = 5;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submit(HazardSubmitDTO dto) {
        Long userId = UserContext.getUserId();
        log.info("用户[{}]提交隐患, shutdownWindowId: {}", userId, dto.getShutdownWindowId());

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        boolean isShutdown = dto.getShutdownWindowId() != null || (dto.getWindowNo() != null && !dto.getWindowNo().isEmpty());

        if (isShutdown) {
            return submitShutdownHazard(dto, user);
        }

        Hazard hazard = new Hazard();
        hazard.setHazardNo(generateHazardNo());
        hazard.setReporterId(userId);
        hazard.setDescription(dto.getDescription());
        hazard.setAiAnalysis(dto.getAiAnalysis());
        hazard.setStatus(Constants.HazardStatus.PENDING);
        hazard.setCurrentLevel(user.getLevel());
        hazard.setRecordType(Constants.RecordType.NORMAL);
        hazard.setFactoryArea(dto.getFactoryArea());
        hazard.setHazardType(dto.getHazardType());
        hazard.setSeverity(dto.getSeverity());
        hazard.setCreateTime(LocalDateTime.now());
        hazard.setUpdateTime(LocalDateTime.now());

        hazardMapper.insert(hazard);
        Long hazardId = hazard.getId();

        if (dto.getImageUrls() != null) {
            saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.REPORT, Constants.ImageCategory.REPORT);
        }

        if (dto.getRegulationIds() != null) {
            saveHazardRegulations(hazardId, dto.getRegulationIds());
        }

        saveHazardLog(hazardId, userId, Constants.LogAction.CREATE, "上报隐患", null);

        return hazardId;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long submitShutdownHazard(HazardSubmitDTO dto, User user) {
        Long userId = user.getId();
        LocalDateTime now = LocalDateTime.now();
        String reportDate = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));

        // 窗口有效性校验：必须存在且进行中
        ShutdownWindow window = null;
        if (dto.getShutdownWindowId() != null) {
            window = shutdownWindowMapper.selectById(dto.getShutdownWindowId());
        }
        if (window == null || window.getStatus() == null || window.getStatus() != 1) {
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "停工窗口不存在或已关闭，无法上报");
        }

        // 检查是否存在同日同点位同分类的未闭环主记录（status != 5）
        HazardVO existing = null;
        if (dto.getWindowNo() != null && dto.getDeviceCode() != null
                && dto.getCheckPoint() != null && dto.getShutdownCategory() != null) {
            existing = hazardMapper.findExistingShutdownHazard(
                    dto.getWindowNo(), dto.getDeviceCode(), dto.getCheckPoint(),
                    dto.getShutdownCategory(), reportDate);
        }

        if (existing != null) {
            // 同点位未闭环：直接并入跟进列表，保留上报人、时间、描述、照片
            addFollowUp(existing.getId(), userId, dto.getDescription(), dto.getImageUrls());
            saveHazardLog(existing.getId(), userId, Constants.LogAction.FOLLOW_UP,
                    "重复上报自动并入跟进", dto.getDescription());
            return existing.getId();
        }

        // 不存在未闭环主记录（新点位 或 旧记录已闭环）：创建新主记录
        Hazard hazard = new Hazard();
        hazard.setHazardNo(generateHazardNo());
        hazard.setReporterId(userId);
        hazard.setDescription(dto.getDescription());
        hazard.setAiAnalysis(dto.getAiAnalysis());
        hazard.setStatus(Constants.HazardStatus.PENDING);
        hazard.setCurrentLevel(user.getLevel());
        hazard.setRecordType(Constants.RecordType.SHUTDOWN_MAIN);
        hazard.setShutdownWindowId(dto.getShutdownWindowId());
        hazard.setWindowNo(dto.getWindowNo());
        hazard.setDeviceCode(dto.getDeviceCode());
        hazard.setCheckPoint(dto.getCheckPoint());
        hazard.setAreaLevel(dto.getAreaLevel());
        hazard.setShutdownCategory(dto.getShutdownCategory());
        hazard.setFactoryArea(dto.getFactoryArea());
        hazard.setHazardType(dto.getHazardType());
        hazard.setSeverity(dto.getSeverity());

        boolean isHighRisk = false;
        if (dto.getShutdownCategory() != null && dto.getAreaLevel() != null) {
            isHighRisk = Constants.ShutdownCategory.isDefaultHighRisk(dto.getShutdownCategory(), dto.getAreaLevel());
        }
        hazard.setIsHighRisk(isHighRisk ? 1 : 0);
        hazard.setIsFocusTrack(0);
        hazard.setIsOverdue(0);
        hazard.setReviewFailCount(0);
        hazard.setRecheckFailCount(0);
        hazard.setDeadline(calculateDeadline(dto.getAreaLevel(), dto.getCustomDeadlineHours(), user.getLevel(), now));
        hazard.setCreateTime(now);
        hazard.setUpdateTime(now);

        hazardMapper.insert(hazard);
        Long hazardId = hazard.getId();

        if (dto.getImageUrls() != null) {
            saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.REPORT, Constants.ImageCategory.REPORT);
        }
        if (dto.getRegulationIds() != null) {
            saveHazardRegulations(hazardId, dto.getRegulationIds());
        }

        saveHazardLog(hazardId, userId, Constants.LogAction.CREATE,
                "上报停工窗口隐患[" + dto.getWindowNo() + "]",
                isHighRisk ? "自动标记为高风险" : null);

        return hazardId;
    }

    private LocalDateTime calculateDeadline(Integer areaLevel, Integer customHours, int userLevel, LocalDateTime now) {
        boolean isUtilityNightShift = areaLevel != null
                && areaLevel == Constants.AreaLevel.UTILITY
                && Constants.AreaLevel.isNightShift(now);

        if (customHours != null && customHours > 0) {
            int defaultHours = Constants.AreaLevel.getDefaultDeadlineHours(areaLevel != null ? areaLevel : 3);

            if (customHours < defaultHours) {
                return now.plusHours(customHours);
            }

            if (customHours == defaultHours) {
                return getDefaultDeadline(areaLevel, isUtilityNightShift, now);
            }

            if (userLevel < 2) {
                throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                    "设置整改时限超过默认值(" + defaultHours + "小时)需要班组长(2级)及以上权限");
            }
            return now.plusHours(customHours);
        }

        return getDefaultDeadline(areaLevel, isUtilityNightShift, now);
    }

    private LocalDateTime getDefaultDeadline(Integer areaLevel, boolean isUtilityNightShift, LocalDateTime now) {
        if (areaLevel == null) {
            return now.plusHours(24);
        }
        if (areaLevel == Constants.AreaLevel.UTILITY && isUtilityNightShift) {
            return Constants.AreaLevel.getUtilityNightDeadline(now);
        }
        int defaultHours = Constants.AreaLevel.getDefaultDeadlineHours(areaLevel);
        return now.plusHours(defaultHours);
    }

    @Override
    public void addFollowUp(Long mainHazardId, Long reporterId, String supplementaryDesc, List<String> imageUrls) {
        User reporter = userMapper.selectById(reporterId);

        HazardFollowUp followUp = new HazardFollowUp();
        followUp.setMainHazardId(mainHazardId);
        followUp.setReporterId(reporterId);
        followUp.setReporterName(reporter != null ? reporter.getNickname() : "");
        followUp.setReportTime(LocalDateTime.now());
        followUp.setSupplementaryDesc(supplementaryDesc);

        if (imageUrls != null && !imageUrls.isEmpty()) {
            try {
                followUp.setImageUrls(objectMapper.writeValueAsString(imageUrls));
            } catch (Exception e) {
                followUp.setImageUrls("[]");
            }
        } else {
            followUp.setImageUrls("[]");
        }

        followUp.setCreateTime(LocalDateTime.now());
        hazardFollowUpMapper.insert(followUp);

        saveHazardLog(mainHazardId, reporterId, Constants.LogAction.FOLLOW_UP,
                "跟进上报", supplementaryDesc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleMergeDecision(MergeDecisionDTO dto) {
        Long userId = UserContext.getUserId();
        User handler = userMapper.selectById(userId);
        if (handler == null) throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        if (handler.getLevel() < 2) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION, "合并判断需要班组长(2级)及以上权限");
        }

        HazardMergeRequest req = mergeRequestMapper.selectById(dto.getMergeRequestId());
        if (req == null) throw BusinessException.of(ErrorCode.DATA_NOT_FOUND, "合并请求不存在");
        if (req.getStatus() != null && req.getStatus() != 0) {
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "该合并请求已处理");
        }

        LocalDateTime now = LocalDateTime.now();
        Long newHazardId = req.getNewHazardId();
        Long mainHazardId = req.getTargetMainHazardId();

        if (dto.getDecision() == 1) {
            // 并入主记录：把新记录标记为已并入，添加follow_up记录
            req.setStatus(1);
            req.setHandlerId(userId);
            req.setHandlerName(handler.getNickname());
            req.setConclusion(dto.getConclusion() != null ? dto.getConclusion() : "并入主记录");
            req.setHandleTime(now);
            mergeRequestMapper.updateById(req);

            // 添加跟进记录
            addFollowUp(mainHazardId, req.getReporterId(), req.getNewDescription(), null);

            // 把新隐患的图片迁移到主记录
            List<HazardImage> newImages = hazardImageMapper.selectList(
                    new LambdaQueryWrapper<HazardImage>().eq(HazardImage::getHazardId, newHazardId));
            for (HazardImage img : newImages) {
                HazardImage copy = new HazardImage();
                copy.setHazardId(mainHazardId);
                copy.setImageUrl(img.getImageUrl());
                copy.setType(img.getType());
                copy.setImageCategory(img.getImageCategory());
                copy.setCreateTime(now);
                hazardImageMapper.insert(copy);
            }

            // 将新记录标记为已并入状态（更新recordType=2保持，status=5但标记为已合并，不影响主流程）
            Hazard newHazard = hazardMapper.selectById(newHazardId);
            newHazard.setStatus(Constants.HazardStatus.CLOSED);
            newHazard.setAcceptResult(1);
            newHazard.setAcceptUserId(userId);
            newHazard.setAcceptTime(now);
            newHazard.setAcceptRemark("并入主记录 " + hazardMapper.selectById(mainHazardId).getHazardNo());
            hazardMapper.updateById(newHazard);

            saveHazardLog(mainHazardId, userId, "merge_approve",
                    "合并通过：并入" + newHazard.getHazardNo(), dto.getConclusion());
        } else if (dto.getDecision() == 2) {
            // 拒绝并入：新记录升级为独立主记录
            req.setStatus(2);
            req.setHandlerId(userId);
            req.setHandlerName(handler.getNickname());
            req.setConclusion(dto.getConclusion() != null ? dto.getConclusion() : "拒绝并入，新开主记录");
            req.setHandleTime(now);
            mergeRequestMapper.updateById(req);

            Hazard newHazard = hazardMapper.selectById(newHazardId);
            newHazard.setRecordType(Constants.RecordType.SHUTDOWN_MAIN);
            newHazard.setParentHazardId(null);
            hazardMapper.updateById(newHazard);

            saveHazardLog(newHazardId, userId, "merge_reject",
                    "合并拒绝：升级为独立主记录", dto.getConclusion());
        } else {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "无效的处理结果");
        }
    }

    @Override
    public List<MergeRequestVO> getPendingMergeRequests(String windowNo) {
        List<HazardMergeRequest> reqs;
        if (windowNo != null && !windowNo.isEmpty()) {
            reqs = mergeRequestMapper.selectList(
                    new LambdaQueryWrapper<HazardMergeRequest>()
                            .eq(HazardMergeRequest::getStatus, 0)
                            .eq(HazardMergeRequest::getWindowNo, windowNo)
                            .orderByDesc(HazardMergeRequest::getCreateTime));
        } else {
            reqs = mergeRequestMapper.selectList(
                    new LambdaQueryWrapper<HazardMergeRequest>()
                            .eq(HazardMergeRequest::getStatus, 0)
                            .orderByDesc(HazardMergeRequest::getCreateTime));
        }
        return reqs.stream().map(this::convertMergeRequest).collect(Collectors.toList());
    }

    private MergeRequestVO convertMergeRequest(HazardMergeRequest req) {
        MergeRequestVO vo = new MergeRequestVO();
        vo.setId(req.getId());
        vo.setNewHazardId(req.getNewHazardId());
        vo.setTargetMainHazardId(req.getTargetMainHazardId());
        vo.setWindowNo(req.getWindowNo());
        vo.setDeviceCode(req.getDeviceCode());
        vo.setCheckPoint(req.getCheckPoint());
        vo.setShutdownCategory(req.getShutdownCategory());
        if (req.getShutdownCategory() != null) {
            vo.setShutdownCategoryText(Constants.ShutdownCategory.getCategoryName(req.getShutdownCategory()));
        }
        vo.setReportDate(req.getReportDate());
        vo.setReporterId(req.getReporterId());
        vo.setReporterName(req.getReporterName());
        vo.setNewDescription(req.getNewDescription());
        vo.setStatus(req.getStatus());
        vo.setStatusText(req.getStatus() == null ? "待判断" :
                req.getStatus() == 0 ? "待判断" : req.getStatus() == 1 ? "已并入" : "已拒绝");
        vo.setHandlerId(req.getHandlerId());
        vo.setHandlerName(req.getHandlerName());
        vo.setConclusion(req.getConclusion());
        vo.setHandleTime(req.getHandleTime());
        vo.setCreateTime(req.getCreateTime());

        Hazard newH = hazardMapper.selectById(req.getNewHazardId());
        if (newH != null) vo.setNewHazardNo(newH.getHazardNo());
        Hazard mainH = hazardMapper.selectById(req.getTargetMainHazardId());
        if (mainH != null) vo.setTargetHazardNo(mainH.getHazardNo());
        return vo;
    }

    @Override
    public List<TimelineEventVO> buildTimeline(Long hazardId) {
        List<TimelineEventVO> events = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        // 1. 操作日志
        List<HazardLog> logs = hazardLogMapper.selectByHazardId(hazardId);
        for (HazardLog log : logs) {
            TimelineEventVO e = new TimelineEventVO();
            e.setAction(log.getAction());
            e.setUserId(log.getUserId());
            e.setUserName(log.getUserName() != null ? log.getUserName() : "");
            e.setTime(log.getCreateTime());
            e.setTimeText(log.getCreateTime() != null ? log.getCreateTime().format(fmt) : "");
            e.setContent(log.getContent() != null ? log.getContent() : "");
            e.setResult(log.getRemark() != null ? log.getRemark() : "");

            String actionName = switch (log.getAction()) {
                case "create" -> "上报";
                case "push" -> "推送";
                case "assign" -> "指派";
                case "rectify" -> "整改";
                case "review" -> "复查";
                case "recheck" -> "复核";
                case "accept" -> "验收";
                case "follow_up" -> "跟进上报";
                case "merge_request" -> "待合并判断";
                case "merge_approve" -> "合并通过";
                case "merge_reject" -> "合并拒绝";
                default -> log.getAction();
            };
            e.setActionName(actionName);
            events.add(e);
        }

        // 2. 跟进记录（follow_up表）
        Hazard h = hazardMapper.selectById(hazardId);
        if (h != null && h.getRecordType() != null && h.getRecordType() == Constants.RecordType.SHUTDOWN_MAIN) {
            List<HazardFollowUp> followUps = hazardFollowUpMapper.selectList(
                    new LambdaQueryWrapper<HazardFollowUp>()
                            .eq(HazardFollowUp::getMainHazardId, hazardId)
                            .orderByAsc(HazardFollowUp::getReportTime));
            for (HazardFollowUp fu : followUps) {
                // 检查是否已在日志中（通过addFollowUp创建的已记录），避免重复
                boolean alreadyExists = events.stream().anyMatch(e ->
                        "follow_up".equals(e.getAction()) && fu.getReporterId().equals(e.getUserId())
                                && fu.getReportTime().equals(e.getTime()));
                if (!alreadyExists) {
                    TimelineEventVO e = new TimelineEventVO();
                    e.setAction("follow_up");
                    e.setActionName("跟进上报");
                    e.setUserId(fu.getReporterId());
                    e.setUserName(fu.getReporterName() != null ? fu.getReporterName() : "");
                    e.setTime(fu.getReportTime());
                    e.setTimeText(fu.getReportTime() != null ? fu.getReportTime().format(fmt) : "");
                    e.setContent(fu.getSupplementaryDesc() != null ? fu.getSupplementaryDesc() : "");
                    events.add(e);
                }
            }
        }

        // 3. 复核记录
        List<HazardRecheck> rechecks = hazardRecheckMapper.selectList(
                new LambdaQueryWrapper<HazardRecheck>()
                        .eq(HazardRecheck::getHazardId, hazardId)
                        .orderByAsc(HazardRecheck::getRecheckTime));
        for (HazardRecheck rc : rechecks) {
            boolean alreadyExists = events.stream().anyMatch(e ->
                    "recheck".equals(e.getAction()) && rc.getRecheckTime().equals(e.getTime()));
            if (!alreadyExists) {
                TimelineEventVO e = new TimelineEventVO();
                e.setAction("recheck");
                e.setActionName("复核" + (rc.getRecheckResult() == 1 ? "通过" : "不通过"));
                e.setUserId(rc.getRecheckUserId());
                User u = userMapper.selectById(rc.getRecheckUserId());
                e.setUserName(u != null ? u.getNickname() : "");
                e.setTime(rc.getRecheckTime());
                e.setTimeText(rc.getRecheckTime() != null ? rc.getRecheckTime().format(fmt) : "");
                e.setContent(rc.getRecheckRemark() != null ? rc.getRecheckRemark() : "");
                e.setResult(rc.getRecheckResult() == 1 ? "通过" : "不通过");
                events.add(e);
            }
        }

        // 按时间排序
        events.sort(Comparator.comparing(TimelineEventVO::getTime, Comparator.nullsLast(Comparator.naturalOrder())));
        int order = 1;
        for (TimelineEventVO e : events) {
            e.setSortOrder(order++);
        }
        return events;
    }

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

        if (hazard.getStatus() != Constants.HazardStatus.PUSHED &&
            hazard.getStatus() != Constants.HazardStatus.PENDING) {
            throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR);
        }

        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        if (currentUser.getLevel() < hazard.getCurrentLevel()) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION,
                "您的层级(" + currentUser.getLevel() + "级)低于隐患当前处理层级(" + hazard.getCurrentLevel() + "级)，无法指派整改人");
        }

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
        hazard.setUpdateTime(LocalDateTime.now());

        boolean isShutdownHighRisk = hazard.getRecordType() != null
                && hazard.getRecordType() >= Constants.RecordType.SHUTDOWN_MAIN
                && hazard.getIsHighRisk() != null
                && hazard.getIsHighRisk() == 1;

        if (isShutdownHighRisk) {
            hazard.setStatus(Constants.HazardStatus.RECHECKING);
        } else {
            hazard.setStatus(Constants.HazardStatus.REVIEWING);
        }

        hazardMapper.updateById(hazard);

        boolean hasBeforeAfter = (dto.getBeforeImageUrls() != null && !dto.getBeforeImageUrls().isEmpty())
                || (dto.getAfterImageUrls() != null && !dto.getAfterImageUrls().isEmpty());

        if (!hasBeforeAfter && dto.getImageUrls() != null && !dto.getImageUrls().isEmpty()) {
            saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.RECTIFY, Constants.ImageCategory.RECTIFY_GENERAL);
        }
        if (dto.getBeforeImageUrls() != null && !dto.getBeforeImageUrls().isEmpty()) {
            saveHazardImages(hazardId, dto.getBeforeImageUrls(), Constants.ImageType.RECTIFY, Constants.ImageCategory.RECTIFY_BEFORE);
        }
        if (dto.getAfterImageUrls() != null && !dto.getAfterImageUrls().isEmpty()) {
            saveHazardImages(hazardId, dto.getAfterImageUrls(), Constants.ImageType.RECTIFY, Constants.ImageCategory.RECTIFY_AFTER);
        } else if (hasBeforeAfter && dto.getImageUrls() != null && !dto.getImageUrls().isEmpty()) {
            saveHazardImages(hazardId, dto.getImageUrls(), Constants.ImageType.RECTIFY, Constants.ImageCategory.RECTIFY_AFTER);
        }

        saveHazardLog(hazardId, userId, Constants.LogAction.RECTIFY,
                "提交整改: " + dto.getRectifyDesc(),
                isShutdownHighRisk ? "高风险隐患，进入待复核" : null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long hazardId, ReviewDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (hazard.getStatus() != Constants.HazardStatus.REVIEWING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_REVIEW);
        }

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
            hazard.setReviewResult(1);
            hazard.setStatus(Constants.HazardStatus.ACCEPTING);
            hazard.setReviewFailCount(0);
            saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW, "复查通过", dto.getRemark());
        } else {
            hazard.setReviewResult(0);
            hazard.setReviewRemark(dto.getRemark());
            hazard.setStatus(Constants.HazardStatus.RECTIFYING);
            hazard.setRectifyDesc(null);
            hazard.setRectifyTime(null);

            int failCount = (hazard.getReviewFailCount() != null ? hazard.getReviewFailCount() : 0) + 1;
            hazard.setReviewFailCount(failCount);

            if (hazard.getRecordType() != null && hazard.getRecordType() >= Constants.RecordType.SHUTDOWN_MAIN
                    && hazard.getShutdownCategory() != null
                    && Constants.ShutdownCategory.isReviewFailUpgradeCategory(hazard.getShutdownCategory())
                    && failCount >= 2
                    && (hazard.getIsHighRisk() == null || hazard.getIsHighRisk() == 0)) {
                hazard.setIsHighRisk(1);
                saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW,
                        "复查不通过，连续2次复查失败，自动升级为高风险", dto.getRemark());
            } else {
                saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW, "复查不通过，退回整改", dto.getRemark());
            }
        }

        hazardMapper.updateById(hazard);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recheck(Long hazardId, RecheckDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (hazard.getStatus() != Constants.HazardStatus.RECHECKING) {
            throw BusinessException.of(ErrorCode.HAZARD_STATUS_ERROR, "当前状态不是待复核");
        }

        if (!dto.getPassed() && (dto.getRemark() == null || dto.getRemark().trim().isEmpty())) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "复核不通过时必须填写不通过原因");
        }

        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        if (currentUser.getLevel() < 2) {
            throw BusinessException.of(ErrorCode.USER_NO_PERMISSION, "复核操作需要班组长(2级)及以上权限");
        }

        LocalDateTime now = LocalDateTime.now();

        HazardRecheck record = new HazardRecheck();
        record.setHazardId(hazardId);
        record.setRecheckResult(dto.getPassed() ? 1 : 0);
        record.setRecheckRemark(dto.getRemark());
        record.setRecheckUserId(userId);
        record.setRecheckUserName(currentUser.getNickname());
        record.setRecheckTime(now);
        record.setCreateTime(now);
        hazardRecheckMapper.insert(record);

        hazard.setRecheckUserId(userId);
        hazard.setRecheckTime(now);
        hazard.setRecheckResult(dto.getPassed() ? 1 : 0);
        hazard.setRecheckRemark(dto.getRemark());
        hazard.setUpdateTime(now);

        if (dto.getPassed()) {
            hazard.setStatus(Constants.HazardStatus.ACCEPTING);
            hazard.setRecheckFailCount(0);
            hazard.setLastRecheckFailTime(null);
            saveHazardLog(hazardId, userId, Constants.LogAction.RECHECK, "复核通过，进入待验收", dto.getRemark());
        } else {
            hazard.setStatus(Constants.HazardStatus.RECTIFYING);
            hazard.setRectifyDesc(null);
            hazard.setRectifyTime(null);

            int failCount = hazard.getRecheckFailCount() != null ? hazard.getRecheckFailCount() : 0;

            if (hazard.getLastRecheckFailTime() != null) {
                Duration dur = Duration.between(hazard.getLastRecheckFailTime(), now);
                if (dur.toHours() > 48) {
                    failCount = 1;
                } else {
                    failCount++;
                }
            } else {
                failCount = 1;
            }

            hazard.setRecheckFailCount(failCount);
            hazard.setLastRecheckFailTime(now);

            if (failCount >= 2) {
                hazard.setIsFocusTrack(1);
                saveHazardLog(hazardId, userId, Constants.LogAction.RECHECK,
                        "复核不通过，48小时内2次复核失败，自动标记为重点跟踪", dto.getRemark());
            } else {
                saveHazardLog(hazardId, userId, Constants.LogAction.RECHECK, "复核不通过，退回整改", dto.getRemark());
            }
        }

        hazardMapper.updateById(hazard);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long hazardId, ReviewDTO dto) {
        Long userId = UserContext.getUserId();
        Hazard hazard = getHazardById(hazardId);

        if (hazard.getStatus() != Constants.HazardStatus.ACCEPTING) {
            throw BusinessException.of(ErrorCode.HAZARD_CANNOT_ACCEPT);
        }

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
            hazard.setAcceptResult(1);
            hazard.setStatus(Constants.HazardStatus.CLOSED);
            hazard.setIsOverdue(0);
            if (hazard.getCreateTime() != null) {
                long hours = Duration.between(hazard.getCreateTime(), hazard.getAcceptTime()).toHours();
                hazard.setCloseDuration((int) hours);
            }
            saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT, "验收通过，隐患闭环", dto.getRemark());
        } else {
            hazard.setAcceptResult(0);
            hazard.setAcceptRemark(dto.getRemark());
            hazard.setStatus(Constants.HazardStatus.REVIEWING);
            hazard.setAcceptUserId(null);
            hazard.setAcceptTime(null);
            saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT, "验收不通过，退回复查", dto.getRemark());
        }

        hazardMapper.updateById(hazard);
    }

    @Override
    public HazardVO getDetail(Long hazardId) {
        HazardVO vo = hazardMapper.selectHazardDetail(hazardId);
        if (vo == null) {
            throw BusinessException.of(ErrorCode.HAZARD_NOT_FOUND);
        }

        enrichHazardVO(vo);

        vo.setFollowUps(getFollowUps(hazardId));
        vo.setRecheckRecords(getRecheckRecords(hazardId));

        // 跟进次数：follow_up表记录数
        long followCount = hazardFollowUpMapper.selectCount(
                new LambdaQueryWrapper<HazardFollowUp>().eq(HazardFollowUp::getMainHazardId, hazardId));
        vo.setFollowUpCount((int) followCount);

        // 完整时间线
        vo.setTimeline(buildTimeline(hazardId));

        List<HazardImage> allImages = vo.getImages();
        if (allImages != null) {
            vo.setImages(allImages.stream()
                    .filter(img -> img.getType() != null && img.getType() == Constants.ImageType.REPORT)
                    .collect(Collectors.toList()));
            vo.setBeforeImages(allImages.stream()
                    .filter(img -> img.getImageCategory() != null && img.getImageCategory() == Constants.ImageCategory.RECTIFY_BEFORE)
                    .collect(Collectors.toList()));
            vo.setAfterImages(allImages.stream()
                    .filter(img -> img.getImageCategory() != null && img.getImageCategory() == Constants.ImageCategory.RECTIFY_AFTER)
                    .collect(Collectors.toList()));
            vo.setRectifyImages(allImages.stream()
                    .filter(img -> img.getType() != null && img.getType() == Constants.ImageType.RECTIFY
                            && (img.getImageCategory() == null
                                || img.getImageCategory() == Constants.ImageCategory.DEFAULT
                                || img.getImageCategory() == Constants.ImageCategory.RECTIFY_GENERAL))
                    .collect(Collectors.toList()));
        } else {
            vo.setImages(Collections.emptyList());
            vo.setBeforeImages(Collections.emptyList());
            vo.setAfterImages(Collections.emptyList());
            vo.setRectifyImages(Collections.emptyList());
        }

        return vo;
    }

    private void enrichHazardVO(HazardVO vo) {
        vo.setStatusText(Constants.HazardStatus.getStatusName(vo.getStatus()));
        vo.setStatusClass(Constants.HazardStatus.getStatusClass(vo.getStatus()));

        if (vo.getRecordType() != null) {
            vo.setRecordTypeText(Constants.RecordType.getTypeName(vo.getRecordType()));
        } else {
            vo.setRecordType(Constants.RecordType.NORMAL);
            vo.setRecordTypeText(Constants.RecordType.getTypeName(Constants.RecordType.NORMAL));
        }
        if (vo.getAreaLevel() != null) {
            vo.setAreaLevelText(Constants.AreaLevel.getLevelName(vo.getAreaLevel()));
        }
        if (vo.getShutdownCategory() != null) {
            vo.setShutdownCategoryText(Constants.ShutdownCategory.getCategoryName(vo.getShutdownCategory()));
        }
        if (vo.getDeviceCode() != null) {
            vo.setDeviceName(Constants.DeviceCode.getDeviceName(vo.getDeviceCode()));
        }
        if (vo.getRecheckResult() != null) {
            vo.setRecheckResultText(vo.getRecheckResult() == 1 ? "通过" : "不通过");
        }

        boolean isClosed = vo.getStatus() != null && vo.getStatus() == Constants.HazardStatus.CLOSED;
        if (vo.getDeadline() != null) {
            vo.setDeadlineText(vo.getDeadline().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            if (!isClosed && LocalDateTime.now().isAfter(vo.getDeadline())) {
                vo.setIsOverdue(1);
                Duration dur = Duration.between(vo.getDeadline(), LocalDateTime.now());
                long hours = dur.toHours();
                if (hours < 24) {
                    vo.setOverdueDurationText(hours + "小时");
                } else {
                    vo.setOverdueDurationText((hours / 24) + "天" + (hours % 24) + "小时");
                }
            } else {
                vo.setIsOverdue(0);
                vo.setOverdueDurationText(null);
            }
        }

        if (vo.getIsFocusTrack() == null) vo.setIsFocusTrack(0);
        if (vo.getIsHighRisk() == null) vo.setIsHighRisk(0);
        if (isClosed) vo.setIsOverdue(0);

        // 跟进次数（只对主记录统计，列表查询时也需要）
        if (vo.getFollowUpCount() == null && vo.getRecordType() != null
                && vo.getRecordType() == Constants.RecordType.SHUTDOWN_MAIN) {
            long cnt = hazardFollowUpMapper.selectCount(
                    new LambdaQueryWrapper<HazardFollowUp>().eq(HazardFollowUp::getMainHazardId, vo.getId()));
            vo.setFollowUpCount((int) cnt);
        } else if (vo.getFollowUpCount() == null) {
            vo.setFollowUpCount(0);
        }
    }

    @Override
    public PageResult<HazardVO> getPage(Integer page, Integer size, Integer status, String keyword) {
        Page<HazardVO> pageParam = new Page<>(page, size);
        IPage<HazardVO> result = hazardMapper.selectHazardPage(pageParam, status, keyword);
        loadImagesForList(result.getRecords());
        result.getRecords().forEach(this::enrichHazardVO);
        return PageResult.of(result);
    }

    @Override
    public PageResult<HazardVO> getPageExt(Integer page, Integer size, Integer status, String keyword,
                                           String windowNo, String deviceCode, Integer areaLevel,
                                           Integer isFocusTrack, Integer isOverdue, Integer isHighRisk,
                                           Integer recordType, String startDate, String endDate) {
        refreshOverdueStatus();
        Page<HazardVO> pageParam = new Page<>(page, size);
        IPage<HazardVO> result = hazardMapper.selectHazardPageExt(pageParam, status, keyword,
                windowNo, deviceCode, areaLevel, isFocusTrack, isOverdue, isHighRisk, recordType, startDate, endDate);
        loadImagesForList(result.getRecords());
        result.getRecords().forEach(this::enrichHazardVO);
        return PageResult.of(result);
    }

    @Override
    public PageResult<HazardVO> getUserHazards(Long userId, Integer page, Integer size, Integer status) {
        Page<HazardVO> pageParam = new Page<>(page, size);
        IPage<HazardVO> result = hazardMapper.selectUserHazards(pageParam, userId, status);
        loadImagesForList(result.getRecords());
        result.getRecords().forEach(this::enrichHazardVO);
        return PageResult.of(result);
    }

    private void loadImagesForList(List<HazardVO> hazardList) {
        if (hazardList == null || hazardList.isEmpty()) {
            return;
        }

        List<Long> hazardIds = hazardList.stream()
                .map(HazardVO::getId)
                .collect(java.util.stream.Collectors.toList());

        List<HazardImage> allImages = hazardImageMapper.selectList(
                new LambdaQueryWrapper<HazardImage>()
                        .in(HazardImage::getHazardId, hazardIds)
                        .eq(HazardImage::getType, Constants.ImageType.REPORT)
        );

        Map<Long, List<HazardImage>> imageMap = allImages.stream()
                .collect(java.util.stream.Collectors.groupingBy(HazardImage::getHazardId));

        for (HazardVO hazard : hazardList) {
            hazard.setImages(imageMap.getOrDefault(hazard.getId(), Collections.emptyList()));
        }
    }

    @Override
    public StatisticsVO getStatistics() {
        StatisticsVO vo = new StatisticsVO();

        vo.setTotal(hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>().eq(Hazard::getRecordType, 0)).intValue());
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
    public void exportExcel(OutputStream outputStream, Integer status, String keyword) {
        try {
            List<HazardVO> hazardList = hazardMapper.selectHazardList(status, keyword);
            hazardList.forEach(this::enrichHazardVO);
            List<HazardExcelDTO> excelDataList = excelConverter.convertListWithShutdown(hazardList);

            EasyExcel.write(outputStream, HazardExcelDTO.class)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .sheet("隐患数据")
                    .doWrite(excelDataList);
        } catch (Exception e) {
            log.error("Excel导出失败", e);
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "Excel导出失败");
        }
    }

    @Override
    public void exportExcelExt(OutputStream outputStream, Integer status, String keyword,
                               String windowNo, String deviceCode, Integer areaLevel,
                               Integer isFocusTrack, Integer isOverdue, Integer isHighRisk,
                               Integer recordType, String startDate, String endDate) {
        try {
            refreshOverdueStatus();
            List<HazardVO> hazardList = hazardMapper.selectHazardListExt(status, keyword,
                    windowNo, deviceCode, areaLevel, isFocusTrack, isOverdue, isHighRisk, recordType, startDate, endDate);
            hazardList.forEach(this::enrichHazardVO);
            List<HazardExcelDTO> excelDataList = excelConverter.convertListWithShutdown(hazardList);

            EasyExcel.write(outputStream, HazardExcelDTO.class)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .sheet("隐患数据")
                    .doWrite(excelDataList);
        } catch (Exception e) {
            log.error("Excel导出失败", e);
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "Excel导出失败");
        }
    }

    @Override
    public DashboardStatisticsVO getDashboardStatistics() {
        DashboardStatisticsVO vo = new DashboardStatisticsVO();

        DashboardStatisticsVO.BasicStatistics basic = new DashboardStatisticsVO.BasicStatistics();
        // 统计排除跟进记录(record_type=2)
        basic.setTotal((int) hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>().ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)));
        basic.setPending(countByStatusExcludingFollowUp(Constants.HazardStatus.PENDING));
        basic.setProcessing(
            countByStatusExcludingFollowUp(Constants.HazardStatus.PUSHED) +
            countByStatusExcludingFollowUp(Constants.HazardStatus.RECTIFYING) +
            countByStatusExcludingFollowUp(Constants.HazardStatus.REVIEWING) +
            countByStatusExcludingFollowUp(Constants.HazardStatus.ACCEPTING) +
            countByStatusExcludingFollowUp(Constants.HazardStatus.RECHECKING)
        );
        basic.setClosed(countByStatusExcludingFollowUp(Constants.HazardStatus.CLOSED));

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
                .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)
                .ge(Hazard::getCreateTime, todayStart)
                .lt(Hazard::getCreateTime, todayEnd)
        ).intValue());

        basic.setTodayClosed(hazardMapper.selectCount(
            new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)
                .ge(Hazard::getAcceptTime, todayStart)
                .lt(Hazard::getAcceptTime, todayEnd)
        ).intValue());

        vo.setBasic(basic);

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
                .eq(Hazard::getFactoryArea, area.getAreaName())
                .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP);

            areaStat.setTotal(hazardMapper.selectCount(wrapper).intValue());
            areaStat.setPending(hazardMapper.selectCount(
                wrapper.clone().eq(Hazard::getStatus, Constants.HazardStatus.PENDING)
            ).intValue());
            areaStat.setProcessing(hazardMapper.selectCount(
                wrapper.clone().in(Hazard::getStatus,
                    Constants.HazardStatus.PUSHED,
                    Constants.HazardStatus.RECTIFYING,
                    Constants.HazardStatus.REVIEWING,
                    Constants.HazardStatus.ACCEPTING,
                    Constants.HazardStatus.RECHECKING)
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

        List<DashboardStatisticsVO.HazardTypeStatistics> hazardTypeList = new ArrayList<>();
        List<HazardType> allTypes = hazardTypeMapper.selectList(
            new LambdaQueryWrapper<HazardType>()
                .eq(HazardType::getStatus, 1)
                .orderByAsc(HazardType::getSortOrder)
        );

        int totalForType = hazardMapper.selectCount(
            new LambdaQueryWrapper<Hazard>()
                .isNotNull(Hazard::getHazardType)
                .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)
        ).intValue();

        for (HazardType type : allTypes) {
            DashboardStatisticsVO.HazardTypeStatistics typeStat = new DashboardStatisticsVO.HazardTypeStatistics();
            typeStat.setHazardType(type.getTypeName());

            int count = hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>()
                    .eq(Hazard::getHazardType, type.getTypeName())
                    .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)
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

        List<DashboardStatisticsVO.SeverityStatistics> severityList = new ArrayList<>();
        int[] severities = {Constants.Severity.GENERAL, Constants.Severity.MAJOR,
                           Constants.Severity.CRITICAL, Constants.Severity.SEVERE};

        for (int sev : severities) {
            DashboardStatisticsVO.SeverityStatistics sevStat = new DashboardStatisticsVO.SeverityStatistics();
            sevStat.setSeverity(sev);
            sevStat.setSeverityName(Constants.Severity.getSeverityName(sev));

            LambdaQueryWrapper<Hazard> wrapper = new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getSeverity, sev)
                .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP);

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

        DashboardStatisticsVO.CloseDurationStatistics durationStat = new DashboardStatisticsVO.CloseDurationStatistics();

        List<Hazard> closedHazards = hazardMapper.selectList(
            new LambdaQueryWrapper<Hazard>()
                .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)
                .isNotNull(Hazard::getCloseDuration)
        );

        if (!closedHazards.isEmpty()) {
            double avgDuration = closedHazards.stream()
                .mapToInt(Hazard::getCloseDuration)
                .average()
                .orElse(0.0);
            durationStat.setAvgDuration(Math.round(avgDuration * 10.0) / 10.0);

            int within24h = 0, within72h = 0, over72h = 0;
            for (Hazard h : closedHazards) {
                int duration = h.getCloseDuration();
                if (duration <= 24) within24h++;
                else if (duration <= 72) within72h++;
                else over72h++;
            }

            durationStat.setWithin24h(within24h);
            durationStat.setWithin72h(within72h);
            durationStat.setOver72h(over72h);

            List<DashboardStatisticsVO.DurationRange> ranges = new ArrayList<>();
            int totalClosed = closedHazards.size();

            DashboardStatisticsVO.DurationRange r1 = new DashboardStatisticsVO.DurationRange();
            r1.setRange("0-24小时"); r1.setCount(within24h);
            r1.setPercentage(totalClosed > 0 ? (double) within24h / totalClosed * 100 : 0.0);
            ranges.add(r1);

            DashboardStatisticsVO.DurationRange r2 = new DashboardStatisticsVO.DurationRange();
            r2.setRange("24-72小时"); r2.setCount(within72h);
            r2.setPercentage(totalClosed > 0 ? (double) within72h / totalClosed * 100 : 0.0);
            ranges.add(r2);

            DashboardStatisticsVO.DurationRange r3 = new DashboardStatisticsVO.DurationRange();
            r3.setRange("72小时以上"); r3.setCount(over72h);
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

        List<DashboardStatisticsVO.TrendStatistics> trendList = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = date.plusDays(1).atStartOfDay();

            DashboardStatisticsVO.TrendStatistics trend = new DashboardStatisticsVO.TrendStatistics();
            trend.setDate(date.format(DateTimeFormatter.ofPattern("MM-dd")));
            trend.setNewCount(hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>()
                    .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)
                    .ge(Hazard::getCreateTime, start)
                    .lt(Hazard::getCreateTime, end)
            ).intValue());
            trend.setClosedCount(hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>()
                    .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                    .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)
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
        try {
            refreshOverdueStatus();
            List<HazardVO> hazardList = hazardMapper.selectHazardsByIds(hazardIds);
            hazardList.forEach(this::enrichHazardVO);
            List<HazardExcelDTO> excelDataList = excelConverter.convertListWithShutdown(hazardList);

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
        if (assignee == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

        for (Long hazardId : hazardIds) {
            Hazard hazard = getHazardById(hazardId);

            if (hazard.getStatus() != Constants.HazardStatus.PUSHED &&
                hazard.getStatus() != Constants.HazardStatus.PENDING) {
                continue;
            }

            if (currentUser.getLevel() < hazard.getCurrentLevel()) {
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
        if (currentUser == null) {
            throw BusinessException.of(ErrorCode.USER_NOT_FOUND);
        }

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
            boolean hasNextLevel = allConfigs.stream()
                .anyMatch(c -> c.getApprovalLevel() == nextLevel);

            if (hasNextLevel) {
                hazard.setApprovalStatus(Constants.ApprovalStatus.PROCESSING);
                hazard.setApprovalLevel(nextLevel);
                saveHazardLog(hazardId, userId, Constants.LogAction.REVIEW,
                        "第" + currentApprovalLevel + "级审批通过，进入下一级审批", remark);
            } else {
                hazard.setApprovalStatus(Constants.ApprovalStatus.APPROVED);
                saveHazardLog(hazardId, userId, Constants.LogAction.ACCEPT,
                        "审批全部通过", remark);
            }
        } else {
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

    @Override
    public List<ShutdownWindowVO> getActiveShutdownWindows() {
        List<ShutdownWindow> windows = shutdownWindowMapper.selectList(
                new LambdaQueryWrapper<ShutdownWindow>()
                        .eq(ShutdownWindow::getStatus, 1)
                        .orderByDesc(ShutdownWindow::getCreateTime)
        );
        return windows.stream().map(this::convertToWindowVO).collect(Collectors.toList());
    }

    @Override
    public List<ShutdownWindowVO> getAllShutdownWindows() {
        List<ShutdownWindow> windows = shutdownWindowMapper.selectList(
                new LambdaQueryWrapper<ShutdownWindow>()
                        .orderByDesc(ShutdownWindow::getCreateTime)
        );
        return windows.stream().map(this::convertToWindowVO).collect(Collectors.toList());
    }

    private ShutdownWindowVO convertToWindowVO(ShutdownWindow w) {
        ShutdownWindowVO vo = new ShutdownWindowVO();
        vo.setId(w.getId());
        vo.setWindowNo(w.getWindowNo());
        vo.setDeviceCode(w.getDeviceCode());
        vo.setDeviceName(Constants.DeviceCode.getDeviceName(w.getDeviceCode()));
        vo.setStartTime(w.getStartTime());
        vo.setEndTime(w.getEndTime());
        vo.setStatus(w.getStatus());
        vo.setDescription(w.getDescription());
        vo.setCreateTime(w.getCreateTime());
        if (w.getStartTime() != null) {
            vo.setStartTimeText(w.getStartTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        }
        if (w.getEndTime() != null) {
            vo.setEndTimeText(w.getEndTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShutdownWindowVO createShutdownWindow(String deviceCode, LocalDateTime startTime, String description) {
        String dateKey = startTime.format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        List<ShutdownWindow> existing = shutdownWindowMapper.selectList(
                new LambdaQueryWrapper<ShutdownWindow>()
                        .likeRight(ShutdownWindow::getWindowNo, "JG-" + deviceCode + "-" + dateKey)
                        .orderByDesc(ShutdownWindow::getWindowNo)
        );

        int seq = existing.size() + 1;
        String windowNo = String.format("JG-%s-%s-%02d", deviceCode, dateKey, seq);

        ShutdownWindow window = new ShutdownWindow();
        window.setWindowNo(windowNo);
        window.setDeviceCode(deviceCode);
        window.setDeviceName(Constants.DeviceCode.getDeviceName(deviceCode));
        window.setStartTime(startTime);
        window.setStatus(1);
        window.setDescription(description);
        window.setCreateTime(LocalDateTime.now());
        window.setUpdateTime(LocalDateTime.now());

        shutdownWindowMapper.insert(window);
        return convertToWindowVO(window);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeShutdownWindow(Long windowId) {
        ShutdownWindow window = shutdownWindowMapper.selectById(windowId);
        if (window == null) {
            throw BusinessException.of(ErrorCode.OPERATION_FAILED, "停工窗口不存在");
        }
        window.setStatus(0);
        window.setEndTime(LocalDateTime.now());
        window.setUpdateTime(LocalDateTime.now());
        shutdownWindowMapper.updateById(window);
    }

    @Override
    public List<RecheckRecordVO> getRecheckRecords(Long hazardId) {
        List<HazardRecheck> records = hazardRecheckMapper.selectList(
                new LambdaQueryWrapper<HazardRecheck>()
                        .eq(HazardRecheck::getHazardId, hazardId)
                        .orderByAsc(HazardRecheck::getRecheckTime)
        );
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        return records.stream().map(r -> {
            RecheckRecordVO vo = new RecheckRecordVO();
            vo.setId(r.getId());
            vo.setHazardId(r.getHazardId());
            vo.setRecheckResult(r.getRecheckResult());
            vo.setRecheckResultText(r.getRecheckResult() == 1 ? "通过" : "不通过");
            vo.setRecheckRemark(r.getRecheckRemark());
            vo.setRecheckUserId(r.getRecheckUserId());
            vo.setRecheckUserName(r.getRecheckUserName());
            vo.setRecheckTime(r.getRecheckTime());
            if (r.getRecheckTime() != null) {
                vo.setRecheckTimeText(r.getRecheckTime().format(fmt));
            }
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public List<FollowUpVO> getFollowUps(Long hazardId) {
        List<HazardFollowUp> followUps = hazardFollowUpMapper.selectList(
                new LambdaQueryWrapper<HazardFollowUp>()
                        .eq(HazardFollowUp::getMainHazardId, hazardId)
                        .orderByAsc(HazardFollowUp::getReportTime)
        );
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        return followUps.stream().map(f -> {
            FollowUpVO vo = new FollowUpVO();
            vo.setId(f.getId());
            vo.setMainHazardId(f.getMainHazardId());
            vo.setReporterId(f.getReporterId());
            vo.setReporterName(f.getReporterName());
            vo.setReportTime(f.getReportTime());
            vo.setSupplementaryDesc(f.getSupplementaryDesc());
            if (f.getReportTime() != null) {
                vo.setReportTimeText(f.getReportTime().format(fmt));
            }
            if (f.getImageUrls() != null && !f.getImageUrls().isEmpty()) {
                try {
                    vo.setImageUrls(objectMapper.readValue(f.getImageUrls(), new TypeReference<List<String>>() {}));
                } catch (Exception e) {
                    vo.setImageUrls(Collections.emptyList());
                }
            } else {
                vo.setImageUrls(Collections.emptyList());
            }
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public List<ShutdownStatisticsVO> getShutdownStatistics(String windowNo) {
        refreshOverdueStatus();
        return hazardMapper.selectShutdownStatistics(windowNo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refreshOverdueStatus() {
        LocalDateTime now = LocalDateTime.now();

        // 1. 将已过期未闭环的标记为逾期
        List<Hazard> overdueHazards = hazardMapper.selectList(
                new LambdaQueryWrapper<Hazard>()
                        .ne(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                        .isNotNull(Hazard::getDeadline)
                        .lt(Hazard::getDeadline, now)
                        .eq(Hazard::getIsOverdue, 0)
        );

        for (Hazard h : overdueHazards) {
            h.setIsOverdue(1);
            h.setUpdateTime(now);
            hazardMapper.updateById(h);
        }

        // 2. 清除已闭环记录的残留逾期标记（避免旧数据干扰）
        List<Hazard> staleOverdue = hazardMapper.selectList(
                new LambdaQueryWrapper<Hazard>()
                        .eq(Hazard::getStatus, Constants.HazardStatus.CLOSED)
                        .eq(Hazard::getIsOverdue, 1)
        );

        for (Hazard h : staleOverdue) {
            h.setIsOverdue(0);
            h.setUpdateTime(now);
            hazardMapper.updateById(h);
        }

        // 3. 清除 deadline已过但刚刚已闭环的（status刚变为CLOSED但is_overdue=1的）
        log.info("更新逾期隐患数量: {}, 清除闭环残留: {}", overdueHazards.size(), staleOverdue.size());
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

    private void saveHazardImages(Long hazardId, List<String> imageUrls, int type, int imageCategory) {
        for (String url : imageUrls) {
            HazardImage image = new HazardImage();
            image.setHazardId(hazardId);
            image.setImageUrl(url);
            image.setType(type);
            image.setImageCategory(imageCategory);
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
        User user = userMapper.selectById(userId);
        HazardLog hazardLog = new HazardLog();
        hazardLog.setHazardId(hazardId);
        hazardLog.setUserId(userId);
        hazardLog.setUserName(user != null ? user.getNickname() : "");
        hazardLog.setAction(action);
        hazardLog.setContent(content);
        hazardLog.setRemark(remark);
        hazardLog.setCreateTime(LocalDateTime.now());
        hazardLogMapper.insert(hazardLog);
    }

    private int countByStatus(int status) {
        return hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>()
                        .eq(Hazard::getStatus, status)
                        .eq(Hazard::getRecordType, 0)
        ).intValue();
    }

    private int countByStatusExcludingFollowUp(int status) {
        return hazardMapper.selectCount(
                new LambdaQueryWrapper<Hazard>()
                        .eq(Hazard::getStatus, status)
                        .ne(Hazard::getRecordType, Constants.RecordType.SHUTDOWN_FOLLOW_UP)
        ).intValue();
    }
}
