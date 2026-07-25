package com.hazard.controller;

import com.hazard.common.Result;
import com.hazard.entity.Regulation;
import com.hazard.service.RegulationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 微信小程序法规控制器
 * 提供法规查询接口
 */
@Slf4j
@RestController
@RequestMapping("/api/wx/regulation")
@RequiredArgsConstructor
public class WxRegulationController {
    
    private final RegulationService regulationService;
    
    /**
     * 获取所有法规列表
     * 
     * @return 法规列表
     */
    @GetMapping("/list")
    public Result<List<Regulation>> list() {
        List<Regulation> list = regulationService.listAll();
        return Result.success(list);
    }
    
    /**
     * 按分类获取法规列表
     * 
     * @param category 分类
     * @return 法规列表
     */
    @GetMapping("/list-by-category")
    public Result<List<Regulation>> listByCategory(@RequestParam String category) {
        List<Regulation> list = regulationService.listByCategory(category);
        return Result.success(list);
    }
    
    /**
     * 搜索法规
     * 
     * @param keyword 关键词
     * @return 法规列表
     */
    @GetMapping("/search")
    public Result<List<Regulation>> search(@RequestParam(required = false) String keyword) {
        List<Regulation> list = regulationService.search(keyword);
        return Result.success(list);
    }
}
