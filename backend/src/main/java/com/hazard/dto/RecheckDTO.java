package com.hazard.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RecheckDTO {

    @NotNull(message = "请选择是否通过")
    private Boolean passed;

    private String remark;
}
