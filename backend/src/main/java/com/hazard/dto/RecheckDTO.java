package com.hazard.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 复核DTO
 * 用于停工窗口高风险隐患整改后的复核(替代复查)
 */
@Data
public class RecheckDTO {

    /**
     * 是否通过
     */
    @NotNull(message = "请选择是否通过")
    private Boolean passed;

    /**
     * 不通过原因/备注(不通过时必填)
     */
    private String reason;
}
