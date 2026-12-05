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
 * 重发作业用例：guard MC_FAILED → MC_GENERATING（生成新 jobRequestId）。
 */
@Component
public class ResendToWorkflowService {

    private final LoiApplicationRepository repository;
    private final EventPublisher eventPublisher;
    private final OperationLogPort operationLog;

    public ResendToWorkflowService(LoiApplicationRepository repository, EventPublisher eventPublisher,
                                   OperationLogPort operationLog) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.operationLog = operationLog;
    }

    @Transactional
    public void resend(String applyNo, Operator op) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));
        loi.resendToWorkflow(op);
        repository.save(loi);
        eventPublisher.publishAll(loi.popEvents());
        operationLog.record(op.getOperatorId(), op.getOperatorName(), "RESEND_TO_WORKFLOW", applyNo, null);
    }
}
