package com.hazard.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 停工窗口跟进记录VO
 */
@Data
public class FollowupVO {

    private Long id;
    private Long hazardId;
    private String windowNo;
    private Long reporterId;
    private String reporterName;
    private LocalDateTime reportTime;
    private String reportTimeText;
    private String supplementDesc;
    /** 原始JSON字符串(数据库字段) */
    private String imageUrls;
    /** 解析后的图片URL列表(服务层填充) */
    private List<String> imageUrlList;
}
