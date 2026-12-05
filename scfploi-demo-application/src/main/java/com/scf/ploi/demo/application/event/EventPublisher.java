package com.scf.ploi.demo.application.event;

import com.scf.ploi.demo.domain.shared.DomainEvent;

import java.util.List;

/**
 * 领域事件发布端口（用例模板第 5 步：与聚合保存同事务）。
 * 实现在 infrastructure（outbox 落表，后台可靠投递，失败指数退避重试）。
 */
public interface EventPublisher {

    void publishAll(List<DomainEvent> events);
}
