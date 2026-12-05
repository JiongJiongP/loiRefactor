package com.scf.ploi.demo.infrastructure.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scf.ploi.demo.application.event.EventPublisher;
import com.scf.ploi.demo.domain.shared.DomainEvent;
import com.scf.ploi.demo.infrastructure.persistence.OutboxEventMapper;
import com.scf.ploi.demo.infrastructure.persistence.OutboxEventPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * outbox 发布器：事件序列化后与业务数据**同一事务**落表（在 @Transactional 用例内被调用）。
 * 后台由 OutboxDispatcher 投递，行 ID 即投递去重键。
 */
@Component
public class OutboxEventPublisher implements EventPublisher {

    private final OutboxEventMapper mapper;
    private final ObjectMapper objectMapper;

    public OutboxEventPublisher(OutboxEventMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishAll(List<DomainEvent> events) {
        for (DomainEvent event : events) {
            OutboxEventPO po = new OutboxEventPO();
            po.setEventType(event.getClass().getName());
            try {
                po.setPayload(objectMapper.writeValueAsString(event));
            } catch (Exception e) {
                throw new IllegalStateException("领域事件序列化失败：" + event.getClass(), e);
            }
            po.setStatus("NEW");
            po.setRetryCount(0);
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateTime(LocalDateTime.now());
            mapper.insert(po);
        }
    }
}
