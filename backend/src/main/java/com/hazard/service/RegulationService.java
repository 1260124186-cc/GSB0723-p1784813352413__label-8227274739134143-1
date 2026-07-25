package com.hazard.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hazard.dto.RegulationDTO;
import com.hazard.entity.Regulation;

import java.util.List;

/**
 * 法规服务接口
 */
public interface RegulationService {
    
    /**
     * 获取所有启用的法规列表
     * 
     * @return 法规列表
     */
    List<Regulation> listAll();
    
    /**
     * 根据分类获取法规列表
     * 
     * @param category 分类
     * @return 法规列表
     */
    List<Regulation> listByCategory(String category);
    
    /**
     * 搜索法规
     * 
     * @param keyword 关键词
     * @return 法规列表
     */
    List<Regulation> search(String keyword);
    
    /**
     * 根据隐患ID获取关联的法规
     * 
     * @param hazardId 隐患ID
     * @return 法规列表
     */
    List<Regulation> getByHazardId(Long hazardId);
    
    /**
     * 分页查询法规(管理后台用)
     * 
     * @param current 当前页
     * @param size 每页条数
     * @param keyword 关键词
     * @param category 分类
     * @return 分页结果
     */
    IPage<Regulation> pageRegulations(Integer current, Integer size, String keyword, String category);
    
    /**
     * 新增法规
     * 
     * @param dto 法规参数
     * @return 法规ID
     */
    Long add(RegulationDTO dto);
    
    /**
     * 修改法规
     * 
     * @param id 法规ID
     * @param dto 法规参数
     */
    void update(Long id, RegulationDTO dto);
    
    /**
     * 删除法规
     * 
     * @param id 法规ID
     */
    void delete(Long id);
}
