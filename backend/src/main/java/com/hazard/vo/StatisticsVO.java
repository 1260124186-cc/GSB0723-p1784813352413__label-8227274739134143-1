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
}
