package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.application.event.EventPublisher;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 发起审批用例（环节 5）：guard ACCEPTED + 信贷信息已确认 → IN_APPROVAL；
 * 事件 LoiApprovalStarted 经 outbox 触发"调审批流系统创建流程"。
 */
@Component
public class StartApprovalService {

    private final LoiApplicationRepository repository;
    private final EventPublisher eventPublisher;
    private final OperationLogPort operationLog;

    public StartApprovalService(LoiApplicationRepository repository, EventPublisher eventPublisher,
                                OperationLogPort operationLog) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.operationLog = operationLog;
    }

    @Transactional
    public void start(String applyNo, Operator op) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));
        loi.startApproval(op);
        repository.save(loi);
        eventPublisher.publishAll(loi.popEvents());
        operationLog.record(op.getOperatorId(), op.getOperatorName(), "START_APPROVAL", applyNo, null);
    }
}
