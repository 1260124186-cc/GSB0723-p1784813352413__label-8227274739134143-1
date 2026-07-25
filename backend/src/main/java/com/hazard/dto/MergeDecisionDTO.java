package com.hazard.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 合并判断请求DTO
 */
@Data
public class MergeDecisionDTO {

    @NotNull(message = "合并请求ID不能为空")
    private Long mergeRequestId;

    /** 1=并入主记录, 2=拒绝(新开主记录) */
    @NotNull(message = "处理结果不能为空")
    private Integer decision;

    /** 处理结论/意见 */
    private String conclusion;
}
