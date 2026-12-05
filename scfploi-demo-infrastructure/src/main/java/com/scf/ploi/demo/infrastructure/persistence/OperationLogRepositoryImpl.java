package com.scf.ploi.demo.infrastructure.persistence;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public class OperationLogRepositoryImpl implements OperationLogPort {

    private final OperationLogMapper mapper;

    public OperationLogRepositoryImpl(OperationLogMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void record(String operatorId, String operatorName, String action, String targetNo, String remark) {
        OperationLogPO po = new OperationLogPO();
        po.setOperatorId(operatorId);
        po.setOperatorName(operatorName);
        po.setAction(action);
        po.setTargetNo(targetNo);
        po.setRemark(remark);
        po.setCreateTime(LocalDateTime.now());
        mapper.insert(po);
    }
}
