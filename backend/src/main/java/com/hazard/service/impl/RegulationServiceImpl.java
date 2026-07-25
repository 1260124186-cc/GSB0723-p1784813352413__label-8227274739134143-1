package com.hazard.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hazard.common.BusinessException;
import com.hazard.common.Constants;
import com.hazard.dto.RegulationDTO;
import com.hazard.entity.Regulation;
import com.hazard.mapper.RegulationMapper;
import com.hazard.service.RegulationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 法规服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegulationServiceImpl implements RegulationService {
    
    private final RegulationMapper regulationMapper;
    
    @Override
    public List<Regulation> listAll() {
        return regulationMapper.selectAllEnabled();
    }
    
    @Override
    public List<Regulation> listByCategory(String category) {
        return regulationMapper.selectByCategory(category);
    }
    
    @Override
    public List<Regulation> search(String keyword) {
        LambdaQueryWrapper<Regulation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Regulation::getStatus, Constants.UserStatus.ENABLED);
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w
                    .like(Regulation::getCode, keyword)
                    .or()
                    .like(Regulation::getTitle, keyword)
                    .or()
                    .like(Regulation::getContent, keyword)
            );
        }
        wrapper.orderBy(true, true, Regulation::getSortOrder);
        return regulationMapper.selectList(wrapper);
    }
    
    @Override
    public List<Regulation> getByHazardId(Long hazardId) {
        return regulationMapper.selectByHazardId(hazardId);
    }
    
    @Override
    public IPage<Regulation> pageRegulations(Integer current, Integer size, String keyword, String category) {
        Page<Regulation> page = new Page<>(current, size);
        
        LambdaQueryWrapper<Regulation> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w
                    .like(Regulation::getCode, keyword)
                    .or()
                    .like(Regulation::getTitle, keyword)
            );
        }
        if (StringUtils.hasText(category)) {
            wrapper.eq(Regulation::getCategory, category);
        }
        wrapper.orderBy(true, true, Regulation::getSortOrder);
        
        return regulationMapper.selectPage(page, wrapper);
    }
    
    @Override
    @Transactional
    public Long add(RegulationDTO dto) {
        // 检查编号是否重复
        LambdaQueryWrapper<Regulation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Regulation::getCode, dto.getCode());
        if (regulationMapper.selectCount(wrapper) > 0) {
            throw new BusinessException("法规编号已存在");
        }
        
        Regulation regulation = new Regulation();
        BeanUtils.copyProperties(dto, regulation);
        regulation.setStatus(Constants.UserStatus.ENABLED);
        if (regulation.getSortOrder() == null) {
            regulation.setSortOrder(0);
        }
        
        regulationMapper.insert(regulation);
        log.info("新增法规成功, id: {}, code: {}", regulation.getId(), regulation.getCode());
        
        return regulation.getId();
    }
    
    @Override
    @Transactional
    public void update(Long id, RegulationDTO dto) {
        Regulation regulation = regulationMapper.selectById(id);
        if (regulation == null) {
            throw new BusinessException("法规不存在");
        }
        
        // 检查编号是否重复(排除自身)
        LambdaQueryWrapper<Regulation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Regulation::getCode, dto.getCode());
        wrapper.ne(Regulation::getId, id);
        if (regulationMapper.selectCount(wrapper) > 0) {
            throw new BusinessException("法规编号已存在");
        }
        
        BeanUtils.copyProperties(dto, regulation);
        regulationMapper.updateById(regulation);
        log.info("更新法规成功, id: {}", id);
    }
    
    @Override
    @Transactional
    public void delete(Long id) {
        Regulation regulation = regulationMapper.selectById(id);
        if (regulation == null) {
            throw new BusinessException("法规不存在");
        }
        
        regulationMapper.deleteById(id);
        log.info("删除法规成功, id: {}", id);
    }
}
