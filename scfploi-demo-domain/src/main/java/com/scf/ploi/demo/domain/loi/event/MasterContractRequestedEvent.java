package com.scf.ploi.demo.domain.loi.event;

import com.scf.ploi.demo.domain.shared.DomainEvent;
import lombok.Value;

/**
 * 已发送作业。副作用：调作业系统生成主合同。
 * 下游幂等键：jobRequestId（发送/重发各自生成新请求号）。
 */
@Value
public class MasterContractRequestedEvent implements DomainEvent {

    String applyNo;
    String jobRequestId;
}
