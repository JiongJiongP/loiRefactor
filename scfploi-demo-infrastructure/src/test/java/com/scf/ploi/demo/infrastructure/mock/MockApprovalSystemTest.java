package com.scf.ploi.demo.infrastructure.mock;

import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO.ApprovalResult;
import com.scf.ploi.demo.application.approval.ApprovalAutoResultEvent;
import com.scf.ploi.demo.domain.loi.model.ApprovalFlowInfo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MockApprovalSystemTest {

    private ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

    private MockApprovalSystem system(String autoReturn) {
        MockApprovalSystem sys = new MockApprovalSystem(publisher);
        sys.setDelayMs(0);
        sys.setAutoReturn(autoReturn);
        return sys;
    }

    private ApprovalAutoResultEvent capturedEvent() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(publisher).publishEvent(captor.capture());
        return (ApprovalAutoResultEvent) captor.getValue();
    }

    @Test
    void startFlow_zeroDelay_autoCompletesAndPublishesPassed() {
        MockApprovalSystem sys = system("pass");

        String flowId = sys.startFlow("LOI1", 1);

        assertThat(flowId).isEqualTo("APR-LOI1-1");
        ApprovalAutoResultEvent evt = capturedEvent();
        assertThat(evt.getApplyNo()).isEqualTo("LOI1");
        assertThat(evt.getApprovalRound()).isEqualTo(1);
        assertThat(evt.getResult()).isEqualTo(ApprovalResult.PASSED);

        ApprovalFlowInfo info = sys.queryFlow("LOI1", flowId);
        assertThat(info.getNodes()).hasSize(4);
        assertThat(info.getNodes())
                .allMatch(n -> n.getStatus() == ApprovalFlowInfo.ApprovalNode.NodeStatus.PASSED);
    }

    @Test
    void autoReturn_toCustomer_publishesReturnCustomer() {
        MockApprovalSystem sys = system("toCustomer");

        sys.startFlow("LOI2", 1);

        assertThat(capturedEvent().getResult()).isEqualTo(ApprovalResult.RETURN_CUSTOMER);
    }

    @Test
    void staleTimer_ofPreviousRound_skipsCompletingNewRound() throws Exception {
        MockApprovalSystem sys = new MockApprovalSystem(publisher);
        sys.setDelayMs(80);
        sys.setAutoReturn("pass");

        sys.startFlow("LOI3", 1); // 第 1 轮：80ms 后完成的定时器已挂起
        sys.startFlow("LOI3", 2); // 第 2 轮：覆盖 flows 中的当前流程

        Thread.sleep(500); // 等两轮定时器都到期

        // 旧轮定时器必须跳过：总共只允许第 2 轮（当前轮）发布一次回执
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(publisher, org.mockito.Mockito.times(1)).publishEvent(captor.capture());
        ApprovalAutoResultEvent evt = (ApprovalAutoResultEvent) captor.getValue();
        assertThat(evt.getApprovalRound()).isEqualTo(2);
        assertThat(evt.getFlowId()).isEqualTo("APR-LOI3-2");
    }
}
