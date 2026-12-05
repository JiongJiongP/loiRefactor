package com.scf.ploi.demo.infrastructure.event;

import com.scf.ploi.demo.domain.loi.event.LoiApprovalStartedEvent;
import com.scf.ploi.demo.domain.shared.DomainEvent;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * outbox 测试专用配置：真实 mapper + 发布器 + 调度器 + 记录型测试 handler。
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@MapperScan("com.scf.ploi.demo.infrastructure.persistence")
@Import({OutboxEventPublisher.class, OutboxDispatcher.class})
public class OutboxTestConfig {

    @Component
    public static class RecordingHandler implements com.scf.ploi.demo.application.event.DomainEventHandler<LoiApprovalStartedEvent> {

        static final AtomicInteger INVOKED = new AtomicInteger();
        static volatile boolean FAIL = false;

        @Override
        public void handle(LoiApprovalStartedEvent event) {
            if (FAIL) {
                throw new IllegalStateException("mock handler 失败");
            }
            INVOKED.incrementAndGet();
        }
    }

    /** 测试观察点：DomainEvent 引用避免未使用告警。 */
    @SuppressWarnings("unused")
    private final Class<DomainEvent> marker = DomainEvent.class;
}
