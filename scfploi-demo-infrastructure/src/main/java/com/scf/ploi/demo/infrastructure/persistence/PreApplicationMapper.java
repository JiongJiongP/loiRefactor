package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 三方预申请表 Mapper（幂等键 channel_code + channel_biz_no 的唯一索引建在 schema.sql）。 */
@Mapper
public interface PreApplicationMapper extends BaseMapper<PreApplicationPO> {
}
