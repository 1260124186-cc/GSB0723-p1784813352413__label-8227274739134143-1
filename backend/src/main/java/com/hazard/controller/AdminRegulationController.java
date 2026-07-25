package com.hazard.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.dto.RegulationDTO;
import com.hazard.entity.Regulation;
import com.hazard.service.RegulationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 管理后台法规管理控制器
 * 处理法规的增删改查
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/regulation")
@RequiredArgsConstructor
public class AdminRegulationController {
    
    private final RegulationService regulationService;
    
    /**
     * 分页查询法规列表
     * 
     * @param current 当前页
     * @param size 每页条数
     * @param keyword 关键词(模糊查询)
     * @param category 分类筛选
     * @return 分页结果
     */
    @GetMapping("/list")
    public Result<PageResult<Regulation>> list(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category) {
        IPage<Regulation> page = regulationService.pageRegulations(current, size, keyword, category);
        return Result.success(PageResult.of(page));
    }
    
    /**
     * 新增法规
     * 
     * @param dto 法规信息
     * @return 法规ID
     */
    @PostMapping
    public Result<Long> add(@Valid @RequestBody RegulationDTO dto) {
        Long id = regulationService.add(dto);
        return Result.success(id);
    }
    
    /**
     * 修改法规
     * 
     * @param id 法规ID
     * @param dto 法规信息
     * @return 操作结果
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody RegulationDTO dto) {
        regulationService.update(id, dto);
        return Result.success();
    }
    
    /**
     * 删除法规
     * 
     * @param id 法规ID
     * @return 操作结果
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        regulationService.delete(id);
        return Result.success();
    }
}
