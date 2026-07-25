package com.hazard.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import java.util.Arrays;
import java.util.List;

/**
 * 文件上传配置属性
 * 从application.yml中读取file前缀的配置
 */
@Data
@Component
@Validated
@ConfigurationProperties(prefix = "file")
public class FileUploadProperties {
    
    /**
     * 文件上传路径
     */
    @NotBlank(message = "文件上传路径不能为空")
    private String uploadPath;
    
    /**
     * 文件访问URL前缀
     */
    @NotBlank(message = "文件访问URL前缀不能为空")
    private String accessPrefix;
    
    /**
     * 允许的图片类型
     */
    private List<String> allowedImageTypes = Arrays.asList(
            "image/jpeg", 
            "image/png", 
            "image/gif", 
            "image/webp"
    );
    
    /**
     * 允许的图片扩展名
     */
    private List<String> allowedExtensions = Arrays.asList(
            ".jpg", ".jpeg", ".png", ".gif", ".webp"
    );
    
    /**
     * 最大文件大小（字节）
     * 默认10MB
     */
    private long maxFileSize = 10 * 1024 * 1024;
    
    /**
     * 是否启用图片压缩
     */
    private boolean enableCompression = true;
    
    /**
     * 压缩后的最大宽度
     */
    private int compressMaxWidth = 1920;
    
    /**
     * 压缩后的最大高度
     */
    private int compressMaxHeight = 1080;
    
    /**
     * 压缩质量（0-1）
     */
    private float compressQuality = 0.8f;
    
    /**
     * 是否生成缩略图
     */
    private boolean generateThumbnail = true;
    
    /**
     * 缩略图宽度
     */
    private int thumbnailWidth = 200;
    
    /**
     * 缩略图高度
     */
    private int thumbnailHeight = 200;
}
