package com.scf.ploi.demo.domain.loi.event;

import com.scf.ploi.demo.domain.shared.DomainEvent;
import lombok.Value;

/**
 * 已开立（终态）。副作用：通知网银/客户——唯一的对外通知（业务确认）。
 */
@Value
public class LoiIssuedEvent implements DomainEvent {

    String applyNo;
    String masterContractNo;
}
