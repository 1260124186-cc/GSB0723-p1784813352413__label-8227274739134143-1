package com.hazard.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 停工窗口高风险复核DTO
 */
@Data
public class RecheckDTO {

    /**
     * 是否复核通过
     */
    @NotNull(message = "请选择复核结果")
    private Boolean passed;

    /**
     * 复核备注/不通过原因(不通过时必填)
     */
    private String remark;
}
