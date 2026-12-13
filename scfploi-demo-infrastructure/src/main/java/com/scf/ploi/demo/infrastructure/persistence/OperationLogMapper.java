package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 操作审计表 Mapper（详情页流水信息按 target_no 查询）。 */
@Mapper
public interface OperationLogMapper extends BaseMapper<OperationLogPO> {
}
