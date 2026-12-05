package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO;
import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 审批回执用例（审批流系统回调，四岗只建模三态）：通过 / 退回发起人 / 退回网银。
 */
@Component
public class HandleApprovalCallbackService {

    private final LoiApplicationRepository repository;
    private final OperationLogPort operationLog;

    public HandleApprovalCallbackService(LoiApplicationRepository repository, OperationLogPort operationLog) {
        this.repository = repository;
        this.operationLog = operationLog;
    }

    @Transactional
    public void handle(String applyNo, ApprovalCallbackRequestDTO req) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));

        // 直连回调路径（未经 outbox handler）时回填流程实例号
        if (loi.getApprovalFlowId() == null && req.getFlowId() != null && !req.getFlowId().isEmpty()) {
            loi.recordApprovalFlowId(req.getFlowId());
        }

        switch (req.getResult()) {
            case PASSED:
                loi.onApprovalPassed();
                break;
            case RETURN_INITIATOR:
                loi.onApprovalReturnedToInitiator(req.getRemark());
                break;
            case RETURN_CUSTOMER:
                loi.onApprovalReturnedToCustomer(req.getRemark());
                break;
            default:
                throw new BusinessException(ErrorCode.ILLEGAL_STATE, "未知审批回执类型");
        }
        repository.save(loi);
        operationLog.record(Operator.system().getOperatorId(), Operator.system().getOperatorName(),
                "APPROVAL_" + req.getResult().name(), applyNo, req.getRemark());
    }
}
