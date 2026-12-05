package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.SupplementaryCreditInfo;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 详情确认用例（4b）：补充信贷信息保存——已受理内的普通动作，不迁状态（业务确认）。
 */
@Component
public class ConfirmCreditInfoService {

    private final LoiApplicationRepository repository;
    private final OperationLogPort operationLog;

    public ConfirmCreditInfoService(LoiApplicationRepository repository, OperationLogPort operationLog) {
        this.repository = repository;
        this.operationLog = operationLog;
    }

    @Transactional
    public void confirm(String applyNo, Operator op, SupplementaryCreditInfo info) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));
        loi.confirmCreditInfo(op, info);
        repository.save(loi);
        operationLog.record(op.getOperatorId(), op.getOperatorName(), "CONFIRM_CREDIT_INFO", applyNo, null);
    }
}
