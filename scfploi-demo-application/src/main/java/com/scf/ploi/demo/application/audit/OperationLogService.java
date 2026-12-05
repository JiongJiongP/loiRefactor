package com.scf.ploi.demo.application.audit;

import org.springframework.stereotype.Component;

/**
 * 审计薄封装（用例模板第 6 步：与业务同事务落表）。
 */
@Component
public class OperationLogService {

    private final OperationLogPort port;

    public OperationLogService(OperationLogPort port) {
        this.port = port;
    }

    public void record(String operatorId, String operatorName, String action, String targetNo, String remark) {
        port.record(operatorId, operatorName, action, targetNo, remark);
    }
}
