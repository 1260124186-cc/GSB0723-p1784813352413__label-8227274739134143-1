package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.ApprovalRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审批流记录Mapper接口
 */
@Mapper
public interface ApprovalRecordMapper extends BaseMapper<ApprovalRecord> {
}
