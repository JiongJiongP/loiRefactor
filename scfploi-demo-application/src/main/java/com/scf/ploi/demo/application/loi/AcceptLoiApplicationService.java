package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.loi.port.RiskSystemPort;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import com.scf.ploi.general.application.MarginAppService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 受理用例（环节 4）：
 * 风控检查 → 调账户中台开户入金（general 共享能力）→ 聚合受理（guard：SUBMITTED + 风控通过）。
 * 任一步失败直接报错、状态不动，可再次受理（业务确认）。
 */
@Component
public class AcceptLoiApplicationService {

    private final LoiApplicationRepository repository;
    private final RiskSystemPort riskSystem;
    private final MarginAppService marginAppService;
    private final OperationLogPort operationLog;

    public AcceptLoiApplicationService(LoiApplicationRepository repository,
                                       RiskSystemPort riskSystem,
                                       MarginAppService marginAppService,
                                       OperationLogPort operationLog) {
        this.repository = repository;
        this.riskSystem = riskSystem;
        this.marginAppService = marginAppService;
        this.operationLog = operationLog;
    }

    @Transactional
    public void accept(String applyNo, Operator op) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));

        RiskCheckResult risk = riskSystem.check(applyNo, loi.getCustomer());
        if (!risk.isPassed()) {
            throw new BusinessException(ErrorCode.RISK_FAILED,
                    "风控检查未通过：" + String.join("；", risk.getReasons()));
        }

        marginAppService.openAndDeposit(loi.getMarginAccount().getAccountNo(),
                loi.getCustomer().getCustomerName(),
                loi.getAmount().getAmount(), loi.getAmount().getCurrency());

        loi.accept(op, risk);
        repository.save(loi);
        operationLog.record(op.getOperatorId(), op.getOperatorName(), "ACCEPT", applyNo, null);
    }
}
