package com.scf.ploi.demo.application.loi;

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
 * 审核回滚用例：已审批/主合同生成失败/待下柜开立 → 已受理，
 * 改补充信贷信息后可重新走 审批→作业→下柜 链路。
 */
@Component
public class RollbackToAcceptService {

    private final LoiApplicationRepository repository;
    private final OperationLogPort operationLog;

    public RollbackToAcceptService(LoiApplicationRepository repository, OperationLogPort operationLog) {
        this.repository = repository;
        this.operationLog = operationLog;
    }

    @Transactional
    public void rollback(String applyNo, Operator op, String remark) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));
        loi.rollbackToAccept(op, remark);
        repository.save(loi);
        operationLog.record(op.getOperatorId(), op.getOperatorName(), "ROLLBACK_TO_ACCEPT", applyNo, remark);
    }
}
