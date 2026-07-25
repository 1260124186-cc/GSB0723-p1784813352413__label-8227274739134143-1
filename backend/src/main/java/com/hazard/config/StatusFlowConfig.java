package com.hazard.config;

import com.hazard.common.Constants;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 状态流转配置
 * 支持自定义隐患处理流程
 * 
 * 默认流程：待处理 -> 已推送 -> 整改中 -> 待复查 -> 待验收 -> 已闭环
 * 
 * 可配置项：
 * 1. 是否允许跳过某些状态
 * 2. 各状态允许的操作
 * 3. 状态流转规则
 * 
 * @author hazard-inspection
 * @version 1.0.0
 */
@Data
@Component
@ConfigurationProperties(prefix = "hazard.status-flow")
public class StatusFlowConfig {
    
    /**
     * 是否允许跳级推送
     * true: 可以从1级直接推送到3级
     * false: 只能逐级推送
     */
    private boolean allowSkipLevel = false;
    
    /**
     * 是否必须指派整改人
     * true: 必须先指派整改人才能进入整改状态
     * false: 可以由任意用户直接整改
     */
    private boolean requireAssignee = true;
    
    /**
     * 复查通过后是否直接闭环（跳过验收）
     * true: 复查通过直接闭环
     * false: 复查通过后还需要验收
     */
    private boolean autoCloseAfterReview = false;
    
    /**
     * 允许验收的最低用户层级
     * 默认4级及以上可以验收
     */
    private int acceptMinLevel = 4;
    
    /**
     * 允许复查的最低用户层级
     * 默认与当前处理层级相同即可
     */
    private int reviewMinLevel = 0;  // 0表示使用当前处理层级
    
    /**
     * 状态流转定义
     * key: 当前状态
     * value: 允许流转到的状态列表
     */
    private Map<Integer, List<Integer>> transitions;
    
    /**
     * 初始化默认流转规则
     */
    public StatusFlowConfig() {
        this.transitions = new HashMap<>();
        
        // 待处理 -> 可以推送（已推送）或直接指派整改（整改中）
        transitions.put(Constants.HazardStatus.PENDING, 
                Arrays.asList(Constants.HazardStatus.PUSHED, Constants.HazardStatus.RECTIFYING));
        
        // 已推送 -> 可以继续推送（已推送）或指派整改（整改中）
        transitions.put(Constants.HazardStatus.PUSHED, 
                Arrays.asList(Constants.HazardStatus.PUSHED, Constants.HazardStatus.RECTIFYING));
        
        // 整改中 -> 提交整改后进入待复查
        transitions.put(Constants.HazardStatus.RECTIFYING, 
                Arrays.asList(Constants.HazardStatus.REVIEWING));
        
        // 待复查 -> 复查通过（待验收）或复查不通过（整改中）
        transitions.put(Constants.HazardStatus.REVIEWING, 
                Arrays.asList(Constants.HazardStatus.ACCEPTING, Constants.HazardStatus.RECTIFYING));
        
        // 待验收 -> 验收通过（已闭环）或验收不通过（待复查）
        transitions.put(Constants.HazardStatus.ACCEPTING, 
                Arrays.asList(Constants.HazardStatus.CLOSED, Constants.HazardStatus.REVIEWING));
        
        // 已闭环 -> 终态，不能再流转
        transitions.put(Constants.HazardStatus.CLOSED, Collections.emptyList());
    }
    
    /**
     * 检查状态流转是否允许
     * 
     * @param fromStatus 当前状态
     * @param toStatus 目标状态
     * @return 是否允许
     */
    public boolean isTransitionAllowed(int fromStatus, int toStatus) {
        List<Integer> allowedTargets = transitions.get(fromStatus);
        return allowedTargets != null && allowedTargets.contains(toStatus);
    }
    
    /**
     * 获取允许的下一步状态列表
     * 
     * @param currentStatus 当前状态
     * @return 允许的状态列表
     */
    public List<Integer> getAllowedNextStatuses(int currentStatus) {
        return transitions.getOrDefault(currentStatus, Collections.emptyList());
    }
    
    /**
     * 检查是否为终态
     * 
     * @param status 状态
     * @return 是否为终态
     */
    public boolean isFinalStatus(int status) {
        List<Integer> next = transitions.get(status);
        return next == null || next.isEmpty();
    }
    
    /**
     * 获取实际的复查最低层级
     * 
     * @param currentLevel 当前处理层级
     * @return 实际的最低层级
     */
    public int getActualReviewMinLevel(int currentLevel) {
        return reviewMinLevel > 0 ? reviewMinLevel : currentLevel;
    }
    
    /**
     * 获取复查通过后的下一状态
     * 
     * @return 下一状态
     */
    public int getStatusAfterReviewPass() {
        return autoCloseAfterReview ? Constants.HazardStatus.CLOSED : Constants.HazardStatus.ACCEPTING;
    }
}
