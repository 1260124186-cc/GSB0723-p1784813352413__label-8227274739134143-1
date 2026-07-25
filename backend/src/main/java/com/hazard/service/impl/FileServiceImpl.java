package com.hazard.service.impl;

import com.hazard.common.BusinessException;
import com.hazard.common.ErrorCode;
import com.hazard.service.FileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * 文件上传服务实现类
 */
@Service
@Slf4j
public class FileServiceImpl implements FileService {
    
    @Value("${file.upload-path:./uploads}")
    private String uploadPath;
    
    @Value("${file.access-prefix:/uploads}")
    private String accessPrefix;
    
    @Value("${server.port:8080}")
    private String serverPort;
    
    @Value("${file.base-url:}")
    private String baseUrl;
    
    private static final List<String> ALLOWED_TYPES = Arrays.asList(
            "image/jpeg", "image/png", "image/gif", "image/webp"
    );
    
    private static final List<String> ALLOWED_EXTENSIONS = Arrays.asList(
            ".jpg", ".jpeg", ".png", ".gif", ".webp"
    );
    
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB
    
    @Override
    public String uploadImage(MultipartFile file) {
        validateFile(file);
        
        try {
            // 生成文件名和路径
            String originalFilename = file.getOriginalFilename();
            String extension = getExtension(originalFilename);
            String newFilename = UUID.randomUUID().toString().replace("-", "") + extension;
            String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            
            // 创建目录
            Path uploadDir = Paths.get(uploadPath, datePath);
            if (!Files.exists(uploadDir)) {
                Files.createDirectories(uploadDir);
            }
            
            // 保存文件
            Path filePath = uploadDir.resolve(newFilename);
            Files.write(filePath, file.getBytes());
            
            log.info("文件上传成功: {} -> {}", originalFilename, filePath);
            
            // 返回访问URL
            String relativePath = accessPrefix + "/" + datePath + "/" + newFilename;
            
            // 如果配置了baseUrl，返回完整URL
            if (baseUrl != null && !baseUrl.isEmpty()) {
                return baseUrl + relativePath;
            }
            
            return relativePath;
            
        } catch (IOException e) {
            log.error("文件上传失败", e);
            throw BusinessException.of(ErrorCode.FILE_UPLOAD_ERROR, "文件上传失败: " + e.getMessage());
        }
    }
    
    @Override
    public void deleteFile(String fileUrl) {
        if (!StringUtils.hasText(fileUrl)) {
            return;
        }
        
        try {
            String relativePath = fileUrl.replace(accessPrefix, "");
            Path filePath = Paths.get(uploadPath, relativePath);
            
            if (Files.exists(filePath)) {
                Files.delete(filePath);
                log.info("文件删除成功: {}", filePath);
            }
        } catch (IOException e) {
            log.error("文件删除失败: {}", fileUrl, e);
        }
    }
    
    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "请选择要上传的文件");
        }
        
        if (file.getSize() > MAX_FILE_SIZE) {
            throw BusinessException.of(ErrorCode.FILE_SIZE_ERROR, "文件大小不能超过10MB");
        }
        
        String contentType = file.getContentType();
        if (!ALLOWED_TYPES.contains(contentType)) {
            throw BusinessException.of(ErrorCode.FILE_TYPE_ERROR, "不支持的文件类型");
        }
        
        String extension = getExtension(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension.toLowerCase())) {
            throw BusinessException.of(ErrorCode.FILE_TYPE_ERROR, "不支持的文件扩展名");
        }
    }
    
    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".")).toLowerCase();
    }
}
