package com.hazard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 整改提交DTO
 */
@Data
public class RectifyDTO {

    /**
     * 整改说明
     */
    @NotBlank(message = "整改说明不能为空")
    @Size(min = 10, max = 500, message = "整改说明长度为10-500个字符")
    private String rectifyDesc;

    /**
     * 整改图片URL列表
     */
    private List<String> imageUrls;

    /**
     * 整改前对比照片URL列表(停工窗口)
     */
    private List<String> beforeImageUrls;

    /**
     * 整改后对比照片URL列表(停工窗口)
     */
    private List<String> afterImageUrls;
}
