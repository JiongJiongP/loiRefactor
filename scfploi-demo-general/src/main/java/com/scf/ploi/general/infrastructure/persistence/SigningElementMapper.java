package com.scf.ploi.general.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 签约要素表 Mapper（签约要素号即主键）。 */
@Mapper
public interface SigningElementMapper extends BaseMapper<SigningElementPO> {
}
