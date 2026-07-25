package com.hazard.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 复查/验收DTO
 */
@Data
public class ReviewDTO {
    
    /**
     * 是否通过
     */
    @NotNull(message = "请选择是否通过")
    private Boolean passed;
    
    /**
     * 备注说明
     */
    private String remark;
}
