package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.application.event.EventPublisher;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.port.CoreSystemPort;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 下柜放款用例（环节 7）：先调核心系统（失败报错、状态不动），成功后聚合落终态 ISSUED；
 * 事件 LoiIssued 经 outbox 触发"通知网银/客户"（唯一对外通知）。
 */
@Component
public class BookAndIssueService {

    private final LoiApplicationRepository repository;
    private final CoreSystemPort coreSystem;
    private final EventPublisher eventPublisher;
    private final OperationLogPort operationLog;

    public BookAndIssueService(LoiApplicationRepository repository, CoreSystemPort coreSystem,
                               EventPublisher eventPublisher, OperationLogPort operationLog) {
        this.repository = repository;
        this.coreSystem = coreSystem;
        this.eventPublisher = eventPublisher;
        this.operationLog = operationLog;
    }

    @Transactional
    public void bookAndIssue(String applyNo, Operator op) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));
        // 状态 guard 先于外部调用：非待下柜状态不触核心系统
        if (loi.getStatus() != com.scf.ploi.demo.domain.loi.model.ApplyStatus.MC_READY) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "仅待下柜开立状态可下柜放款");
        }
        coreSystem.bookAndIssue(applyNo, loi.getAmount(), loi.getMasterContractNo(),
                loi.getCustomer(), loi.getMarginAccount());
        loi.bookAndIssue(op);
        repository.save(loi);
        eventPublisher.publishAll(loi.popEvents());
        operationLog.record(op.getOperatorId(), op.getOperatorName(), "BOOK_AND_ISSUE", applyNo, null);
    }
}
