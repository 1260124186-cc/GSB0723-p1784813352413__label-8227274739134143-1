package com.hazard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class RectifyDTO {

    @NotBlank(message = "整改说明不能为空")
    @Size(min = 10, max = 500, message = "整改说明长度为10-500个字符")
    private String rectifyDesc;

    private List<String> imageUrls;

    private List<String> beforeImageUrls;

    private List<String> afterImageUrls;
}
