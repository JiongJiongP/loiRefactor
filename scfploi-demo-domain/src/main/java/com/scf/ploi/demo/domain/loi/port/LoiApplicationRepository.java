package com.scf.ploi.demo.domain.loi.port;

import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;

import java.util.List;
import java.util.Optional;

public interface LoiApplicationRepository {

    Optional<LoiApplicationDO> findById(LoiApplyId id);

    void save(LoiApplicationDO application);

    List<LoiApplicationDO> findByStatus(ApplyStatus status);
}
