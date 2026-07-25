package com.hazard.controller;

import com.hazard.common.Result;
import com.hazard.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 微信小程序文件上传控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/wx/file")
@RequiredArgsConstructor
public class WxFileController {
    
    private final FileService fileService;
    
    /**
     * 上传图片
     * 
     * @param file 图片文件
     * @return 图片访问URL
     */
    @PostMapping("/upload")
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        log.info("接收到文件上传请求: {}, 大小: {} bytes", 
                file.getOriginalFilename(), file.getSize());
        
        String url = fileService.uploadImage(file);
        
        log.info("文件上传成功, URL: {}", url);
        return Result.success(url);
    }
    
    /**
     * 删除文件
     * 
     * @param fileUrl 文件URL
     * @return 操作结果
     */
    @DeleteMapping("/delete")
    public Result<Void> delete(@RequestParam("url") String fileUrl) {
        log.info("接收到文件删除请求: {}", fileUrl);
        
        fileService.deleteFile(fileUrl);
        
        return Result.success();
    }
}
