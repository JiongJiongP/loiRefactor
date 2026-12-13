package com.scf.ploi.general.domain.port;

import com.scf.ploi.general.domain.model.SigningElementDO;

import java.util.Optional;

/**
 * 签约要素仓储端口（general 共享上下文，所有权归 general）。
 */
public interface SigningElementRepository {

    Optional<SigningElementDO> findById(String signingElementNo);

    void save(SigningElementDO element);
}
