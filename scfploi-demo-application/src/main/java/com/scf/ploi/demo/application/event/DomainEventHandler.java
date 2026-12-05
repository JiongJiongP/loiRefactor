package com.scf.ploi.demo.application.event;

import com.scf.ploi.demo.domain.shared.DomainEvent;

/**
 * 领域事件处理器（按事件类型自动注册，handler 必须幂等——设计文档 §10）。
 */
public interface DomainEventHandler<T extends DomainEvent> {

    void handle(T event);
}
