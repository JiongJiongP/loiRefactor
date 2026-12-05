package com.scf.ploi.general.domain.port;

import com.scf.ploi.general.domain.model.SigningElementDO;

import java.util.Optional;

public interface SigningElementRepository {

    Optional<SigningElementDO> findById(String signingElementNo);

    void save(SigningElementDO element);
}
