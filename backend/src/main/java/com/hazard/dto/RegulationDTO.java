package com.hazard.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 法规新增/修改请求DTO
 */
@Data
public class RegulationDTO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 法规编号
     */
    @NotBlank(message = "法规编号不能为空")
    private String code;
    
    /**
     * 法规标题
     */
    @NotBlank(message = "法规标题不能为空")
    private String title;
    
    /**
     * 法规内容
     */
    @NotBlank(message = "法规内容不能为空")
    private String content;
    
    /**
     * 分类
     */
    private String category;
    
    /**
     * 排序序号
     */
    private Integer sortOrder;
}
