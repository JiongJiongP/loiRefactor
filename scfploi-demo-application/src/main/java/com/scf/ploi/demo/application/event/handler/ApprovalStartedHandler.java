package com.scf.ploi.demo.application.event.handler;

import com.scf.ploi.demo.application.event.DomainEventHandler;
import com.scf.ploi.demo.domain.loi.event.LoiApprovalStartedEvent;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.port.ApprovalSystemPort;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * LoiApprovalStarted 处理器：调审批流系统创建流程。
 * 幂等（设计文档 §10）：outbox 行 ID 负责投递去重；下游幂等键 = applyNo + approvalRound——
 * 本轮已回填 approvalFlowId 则跳过；退回发起人/审核回滚后新一轮（round+1）flowId 为空，再次调用。
 */
@Component
public class ApprovalStartedHandler implements DomainEventHandler<LoiApprovalStartedEvent> {

    private static final Logger log = LoggerFactory.getLogger(ApprovalStartedHandler.class);

    private final LoiApplicationRepository repository;
    private final ApprovalSystemPort approvalSystem;

    public ApprovalStartedHandler(LoiApplicationRepository repository, ApprovalSystemPort approvalSystem) {
        this.repository = repository;
        this.approvalSystem = approvalSystem;
    }

    @Override
    @Transactional
    public void handle(LoiApprovalStartedEvent event) {
        Optional<LoiApplicationDO> found = repository.findById(LoiApplyId.of(event.getApplyNo()));
        if (!found.isPresent()) {
            log.warn("审批发起事件对应的申请不存在，跳过：{}", event.getApplyNo());
            return;
        }
        LoiApplicationDO loi = found.get();
        if (loi.getApprovalRound() == event.getApprovalRound() && loi.getApprovalFlowId() != null) {
            log.info("本轮审批流已创建，幂等跳过：{} round={}", event.getApplyNo(), event.getApprovalRound());
            return;
        }
        log.info("创建审批流：{} round={} 当前flowId={}", event.getApplyNo(), event.getApprovalRound(),
                loi.getApprovalFlowId());
        String flowId = approvalSystem.startFlow(event.getApplyNo(), event.getApprovalRound());
        loi.recordApprovalFlowId(flowId);
        repository.save(loi);
    }
}
