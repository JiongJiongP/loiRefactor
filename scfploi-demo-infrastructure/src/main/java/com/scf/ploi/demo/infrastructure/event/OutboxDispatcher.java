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
 * - 周期加载 NEW 且到期的事件 → **先条件更新认领**（NEW→PROCESSING，防调度线程与手动 dispatchOnce /
 *   多实例并发重复投递，行 ID 去重承诺靠认领兜底）→ 按事件类型路由到所有 handler → 全部成功置 SUCCESS；
 * - 任一 handler 失败：retry_count+1、next_retry_time 指数退避（2^retry × 基础秒数），满 5 次置 DEAD（人工介入）；
 * - dispatchOnce() 供测试与演示直接调用。
 * <p>
 * DEMO 简化：进程崩溃遗留的 PROCESSING 行无恢复机制（生产换 MQ + 可见性超时，见实施指南 §4）。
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

    /** 定时投递（生产替换点：此处改为发 MQ，handler 结构不变，见实施指南 §4）。 */
    @Scheduled(fixedDelayString = "${demo.outbox.dispatch-interval-ms:5000}")
    public void scheduledDispatch() {
        dispatchOnce();
    }

    /** 单轮投递：拉取 NEW 且已到期（next_retry_time 为空或已过）的事件逐条投递，返回处理条数。 */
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

    /**
     * 单条投递：条件更新认领（NEW→PROCESSING）→ 反序列化并路由到全部匹配 handler（全部成功才置 SUCCESS）。
     * 认领失败说明已被其他线程/实例处理，直接跳过——handler 幂等是"检查后执行"，
     * 认领前的并发窗口必须靠本条件更新关闭。
     * 任一 handler 失败 → retry_count+1、指数退避（2^retry × 基础秒数）、满 MAX_RETRY 次置 DEAD（人工介入）。
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void dispatch(OutboxEventPO po) {
        int claimed = mapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<OutboxEventPO>()
                .eq("id", po.getId()).eq("status", "NEW")
                .set("status", "PROCESSING"));
        if (claimed == 0) {
            return; // 未认领到：并发下已被其他调度线程/实例抢先
        }
        try {
            Class<?> eventType = Class.forName(po.getEventType());
            DomainEvent event = (DomainEvent) objectMapper.readValue(po.getPayload(), eventType);
            for (DomainEventHandler handler : handlersFor(eventType)) {
                handler.handle(event);
            }
            po.setStatus("SUCCESS");
            po.setLastError("");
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

    /**
     * 按事件类型路由：从 Spring 容器收集 DomainEventHandler，解析泛型实参匹配事件类型（可多个 handler）。
     * <p>
     * 必须从代理目标类解析泛型：@Transactional handler 若被 JDK 动态代理
     * （proxy-target-class=false），handler.getClass() 是 $ProxyN，泛型解析会退化到
     * DomainEvent 上界，导致所有 handler 匹配所有事件、投递时 ClassCastException 进死信。
     */
    @SuppressWarnings("rawtypes")
    private List<DomainEventHandler> handlersFor(Class<?> eventType) {
        List<DomainEventHandler> result = new ArrayList<>();
        Map<String, DomainEventHandler> beans = context.getBeansOfType(DomainEventHandler.class);
        for (DomainEventHandler handler : beans.values()) {
            Class<?> targetClass = org.springframework.aop.framework.AopProxyUtils.ultimateTargetClass(handler);
            ResolvableType rt = ResolvableType.forClass(targetClass).as(DomainEventHandler.class);
            Class<?> type = rt.getGeneric(0).resolve();
            if (type != null && type.isAssignableFrom(eventType)) {
                result.add(handler);
            }
        }
        return result;
    }

    /** 错误信息截断到 900 字符（last_error 列长度限制）。 */
    private String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() > 900 ? s.substring(0, 900) : s;
    }
}
