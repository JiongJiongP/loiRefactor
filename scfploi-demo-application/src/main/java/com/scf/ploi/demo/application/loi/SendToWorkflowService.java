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
 * 发送作业用例（环节 6）：guard APPROVED → MC_GENERATING；
 * 事件 MasterContractRequested 经 outbox 触发"调作业系统生成主合同"。
 */
@Component
public class SendToWorkflowService {

    private final LoiApplicationRepository repository;
    private final EventPublisher eventPublisher;
    private final OperationLogPort operationLog;

    public SendToWorkflowService(LoiApplicationRepository repository, EventPublisher eventPublisher,
                                 OperationLogPort operationLog) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.operationLog = operationLog;
    }

    @Transactional
    public void send(String applyNo, Operator op) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));
        loi.sendToWorkflow(op);
        repository.save(loi);
        eventPublisher.publishAll(loi.popEvents());
        operationLog.record(op.getOperatorId(), op.getOperatorName(), "SEND_TO_WORKFLOW", applyNo, null);
    }
}
