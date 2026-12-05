package com.scf.ploi.demo.application.event.handler;

import com.scf.ploi.demo.application.event.DomainEventHandler;
import com.scf.ploi.demo.domain.loi.event.LoiIssuedEvent;
import com.scf.ploi.demo.domain.loi.port.EbankNotifierPort;
import org.springframework.stereotype.Component;

/**
 * LoiIssued 处理器：通知网银/客户——唯一的对外通知（业务确认）。
 * 幂等依赖下游 port 实现去重（demo 的 mock 用 Set 记录，天然幂等；生产依赖网银幂等或通知去重表，见实施指南）。
 */
@Component
public class LoiIssuedHandler implements DomainEventHandler<LoiIssuedEvent> {

    private final EbankNotifierPort ebankNotifier;

    public LoiIssuedHandler(EbankNotifierPort ebankNotifier) {
        this.ebankNotifier = ebankNotifier;
    }

    @Override
    public void handle(LoiIssuedEvent event) {
        ebankNotifier.notifyIssued(event.getApplyNo());
    }
}
