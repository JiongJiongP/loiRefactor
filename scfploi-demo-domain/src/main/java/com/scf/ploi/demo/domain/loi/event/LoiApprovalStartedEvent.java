package com.scf.ploi.demo.domain.loi.event;

import com.scf.ploi.demo.domain.shared.DomainEvent;
import lombok.Value;

/**
 * 审批已发起。副作用：调审批流系统创建流程。
 * 下游幂等键：applyNo + approvalRound（同一笔申请可合法发起多轮审批）。
 */
@Value
public class LoiApprovalStartedEvent implements DomainEvent {

    String applyNo;
    int approvalRound;
}
