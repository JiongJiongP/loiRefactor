package com.scf.ploi.general.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 保证金账户表 Mapper（账号即主键）。 */
@Mapper
public interface MarginAccountMapper extends BaseMapper<MarginAccountPO> {
}
