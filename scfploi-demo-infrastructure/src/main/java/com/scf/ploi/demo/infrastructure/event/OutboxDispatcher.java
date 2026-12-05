package com.scf.ploi.demo.infrastructure.event;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scf.ploi.demo.application.event.DomainEventHandler;
import com.scf.ploi.demo.domain.shared.DomainEvent;
import com.scf.ploi.demo.infrastructure.persistence.OutboxEventMapper;
import com.scf.ploi.demo.infrastructure.persistence.OutboxEventPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.core.ResolvableType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * outbox 投递器：
 * - 周期加载 NEW 且到期的事件 → 按事件类型路由到所有 handler → 全部成功置 SUCCESS；
 * - 任一 handler 失败：retry_count+1、next_retry_time 指数退避（2^retry × 基础秒数），满 5 次置 DEAD（人工介入）；
 * - dispatchOnce() 供测试与演示直接调用。
 */
@Component
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
    private static final int MAX_RETRY = 5;

    private final OutboxEventMapper mapper;
    private final ObjectMapper objectMapper;
    private final ApplicationContext context;

    @Value("${demo.outbox.retry-base-seconds:2}")
    private long retryBaseSeconds;

    public OutboxDispatcher(OutboxEventMapper mapper, ObjectMapper objectMapper, ApplicationContext context) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        this.context = context;
    }

    @Scheduled(fixedDelayString = "${demo.outbox.dispatch-interval-ms:5000}")
    public void scheduledDispatch() {
        dispatchOnce();
    }

    public int dispatchOnce() {
        List<OutboxEventPO> due = mapper.selectList(new QueryWrapper<OutboxEventPO>()
                .eq("status", "NEW")
                .and(w -> w.isNull("next_retry_time").or().le("next_retry_time", LocalDateTime.now())));
        int processed = 0;
        for (OutboxEventPO po : due) {
            dispatch(po);
            processed++;
        }
        return processed;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void dispatch(OutboxEventPO po) {
        try {
            Class<?> eventType = Class.forName(po.getEventType());
            DomainEvent event = (DomainEvent) objectMapper.readValue(po.getPayload(), eventType);
            for (DomainEventHandler handler : handlersFor(eventType)) {
                handler.handle(event);
            }
            po.setStatus("SUCCESS");
            po.setLastError(null);
        } catch (Exception e) {
            int retry = (po.getRetryCount() == null ? 0 : po.getRetryCount()) + 1;
            po.setRetryCount(retry);
            po.setLastError(truncate(e.getMessage()));
            long backoffSeconds = retryBaseSeconds * (1L << (retry - 1));
            // H2 写 TIMESTAMP 会向秒取整，退避为 0 时置为过去 1ms，保证"立即可重试"语义成立
            LocalDateTime next = LocalDateTime.now().plusSeconds(backoffSeconds);
            po.setNextRetryTime(backoffSeconds == 0 ? next.minusNanos(1_000_000) : next);
            po.setStatus(retry >= MAX_RETRY ? "DEAD" : "NEW");
            log.warn("outbox 投递失败 {}（第 {} 次）：{}", po.getId(), retry, e.getMessage());
        }
        po.setUpdateTime(LocalDateTime.now());
        mapper.updateById(po);
    }

    @SuppressWarnings("rawtypes")
    private List<DomainEventHandler> handlersFor(Class<?> eventType) {
        List<DomainEventHandler> result = new ArrayList<>();
        Map<String, DomainEventHandler> beans = context.getBeansOfType(DomainEventHandler.class);
        for (DomainEventHandler handler : beans.values()) {
            ResolvableType rt = ResolvableType.forClass(handler.getClass()).as(DomainEventHandler.class);
            Class<?> type = rt.getGeneric(0).resolve();
            if (type != null && type.isAssignableFrom(eventType)) {
                result.add(handler);
            }
        }
        return result;
    }

    private String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() > 900 ? s.substring(0, 900) : s;
    }
}
