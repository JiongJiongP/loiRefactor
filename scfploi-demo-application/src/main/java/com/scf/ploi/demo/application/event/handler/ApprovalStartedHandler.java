package com.scf.ploi.demo.application.event.handler;

import com.scf.ploi.demo.application.event.DomainEventHandler;
import com.scf.ploi.demo.domain.loi.event.LoiApprovalStartedEvent;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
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
 * ① 过期轮次事件（round 与聚合当前轮不一致）直接跳过；
 * ② 本轮已回填 approvalFlowId 则跳过；
 * ③ startFlow 后重载聚合再回填：mock 0ms 同步完成时回执先于本处理器落库，不得用陈旧副本覆盖状态。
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
        if (loi.getApprovalRound() != event.getApprovalRound()) {
            log.info("过期轮次的审批发起事件，跳过：{} eventRound={} currentRound={}",
                    event.getApplyNo(), event.getApprovalRound(), loi.getApprovalRound());
            return;
        }
        if (loi.getApprovalFlowId() != null) {
            log.info("本轮审批流已创建，幂等跳过：{} round={}", event.getApplyNo(), event.getApprovalRound());
            return;
        }
        log.info("创建审批流：{} round={}", event.getApplyNo(), event.getApprovalRound());
        String flowId = approvalSystem.startFlow(event.getApplyNo(), event.getApprovalRound());

        // 重载后再回填：外部调用期间状态可能已被回执改变（如 0ms 同步完成的 mock），
        // 且必须复核轮次——慢 startFlow 返回时申请可能已进入下一轮，
        // 不得把旧轮的实例号挂到新一轮上。
        Optional<LoiApplicationDO> refreshed = repository.findById(LoiApplyId.of(event.getApplyNo()));
        if (refreshed.isPresent() && refreshed.get().getStatus() == ApplyStatus.IN_APPROVAL
                && refreshed.get().getApprovalRound() == event.getApprovalRound()
                && refreshed.get().getApprovalFlowId() == null) {
            refreshed.get().recordApprovalFlowId(flowId);
            repository.save(refreshed.get());
        } else {
            log.warn("审批回执先于投递到达、轮次已变化或已回填，跳过回填：{}", event.getApplyNo());
        }
    }
}
