package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 领域事件发件箱 Mapper（投递器按 status=NEW 且到期拉取）。 */
@Mapper
public interface OutboxEventMapper extends BaseMapper<OutboxEventPO> {
}
