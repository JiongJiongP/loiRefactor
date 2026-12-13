package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 开立申请表 Mapper（CRUD 走 MyBatis-Plus BaseMapper，复杂 SQL 生产加 XML）。 */
@Mapper
public interface LoiApplicationMapper extends BaseMapper<LoiApplicationPO> {
}
