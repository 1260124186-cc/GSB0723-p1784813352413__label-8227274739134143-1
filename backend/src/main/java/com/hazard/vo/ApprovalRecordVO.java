package com.hazard.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 审批记录视图对象
 */
@Data
public class ApprovalRecordVO {

    private Long id;
    private Long hazardId;
    private Integer approvalLevel;
    private String levelName;
    private Long approverId;
    private String approverName;
    private Integer approvalResult;
    private String approvalResultName;
    private String approvalRemark;
    private LocalDateTime approvalTime;
    private LocalDateTime createTime;
}
