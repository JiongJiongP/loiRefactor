package com.scf.ploi.demo.application.preapply;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 背景审核用例（通过 → 已确认，网银可见；驳回 → 已退回，渠道可重推）。
 */
@Component
public class ReviewPreApplicationService {

    private final PreApplicationRepository repository;
    private final OperationLogPort operationLog;

    public ReviewPreApplicationService(PreApplicationRepository repository, OperationLogPort operationLog) {
        this.repository = repository;
        this.operationLog = operationLog;
    }

    @Transactional
    public void review(String preApplyNo, Operator op, Boolean pass, String reason) {
        if (pass == null) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "审核结论不能为空（pass 必传）");
        }
        if (!pass && (reason == null || reason.trim().isEmpty())) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "驳回时审核原因必填");
        }
        PreApplicationDO p = repository.findById(PreApplyId.of(preApplyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "预申请不存在：" + preApplyNo));
        if (pass) {
            p.reviewPassed(op);
        } else {
            p.reviewRejected(op, reason);
        }
        repository.save(p);
        operationLog.record(op.getOperatorId(), op.getOperatorName(),
                pass ? "PRE_APPLY_REVIEW_PASSED" : "PRE_APPLY_REVIEW_REJECTED", preApplyNo, reason);
    }
}
