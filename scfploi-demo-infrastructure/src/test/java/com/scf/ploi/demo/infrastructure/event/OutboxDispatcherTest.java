package com.scf.ploi.demo.infrastructure.event;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.scf.ploi.demo.domain.loi.event.LoiApprovalStartedEvent;
import com.scf.ploi.demo.infrastructure.persistence.OutboxEventMapper;
import com.scf.ploi.demo.infrastructure.persistence.OutboxEventPO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = OutboxTestConfig.class)
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:outboxtest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:schema.sql",
        "demo.outbox.retry-base-seconds=0"
})
class OutboxDispatcherTest {

    @Autowired
    private OutboxEventPublisher publisher;

    @Autowired
    private OutboxDispatcher dispatcher;

    @Autowired
    private OutboxEventMapper mapper;

    @BeforeEach
    void reset() {
        OutboxTestConfig.RecordingHandler.INVOKED.set(0);
        OutboxTestConfig.RecordingHandler.FAIL = false;
    }

    @AfterEach
    void resetFail() {
        OutboxTestConfig.RecordingHandler.FAIL = false;
    }

    private void publishOne() {
        publisher.publishAll(Collections.singletonList(
                new LoiApprovalStartedEvent("LOI-OB1", 1)));
    }

    private OutboxEventPO onlyRow() {
        return mapper.selectList(new QueryWrapper<>()).get(0);
    }

    @Test
    void dispatchOnce_invokesHandlerAndMarksSuccess() {
        publishOne();

        int processed = dispatcher.dispatchOnce();

        assertThat(processed).isEqualTo(1);
        assertThat(OutboxTestConfig.RecordingHandler.INVOKED.get()).isEqualTo(1);
        assertThat(onlyRow().getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void successRow_isNotDispatchedAgain() {
        publishOne();
        dispatcher.dispatchOnce();

        dispatcher.dispatchOnce();

        assertThat(OutboxTestConfig.RecordingHandler.INVOKED.get()).isEqualTo(1);
    }

    @Test
    void handlerFailure_retriesWithBackoffCounter() {
        OutboxTestConfig.RecordingHandler.FAIL = true;
        publishOne();

        dispatcher.dispatchOnce();

        OutboxEventPO po = onlyRow();
        assertThat(po.getStatus()).isEqualTo("NEW");
        assertThat(po.getRetryCount()).isEqualTo(1);
        assertThat(po.getLastError()).contains("mock handler 失败");
    }

    @Test
    void fiveFailures_marksDead() {
        OutboxTestConfig.RecordingHandler.FAIL = true;
        publishOne();

        for (int i = 0; i < 5; i++) {
            dispatcher.dispatchOnce();
        }

        assertThat(onlyRow().getStatus()).isEqualTo("DEAD");
        assertThat(onlyRow().getRetryCount()).isEqualTo(5);
    }
}
