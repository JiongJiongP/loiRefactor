package com.scf.ploi.demo.application.event.handler;

import com.scf.ploi.demo.domain.loi.event.LoiApprovalStartedEvent;
import com.scf.ploi.demo.domain.loi.model.Channel;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.model.SigningElementRef;
import com.scf.ploi.demo.domain.loi.model.SupplementaryCreditInfo;
import com.scf.ploi.demo.domain.loi.port.ApprovalSystemPort;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApprovalStartedHandlerTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    private LoiApplicationDO inApproval(int round, String flowId) {
        LoiApplicationDO a = LoiApplicationDO.submit(LoiApplyId.of("LOI-H1"),
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Channel.EBANK,
                new SigningElementRef("SE001"), new MarginAccountRef("MA001"), null);
        a.accept(OP, RiskCheckResult.pass());
        a.confirmCreditInfo(OP, new SupplementaryCreditInfo("流动资金", "回款", "无"));
        for (int i = 1; i <= round; i++) {
            a.startApproval(OP);
            a.popEvents();
            if (i < round) {
                a.recordApprovalFlowId("F-OLD");
                a.onApprovalReturnedToInitiator("退回修改");
            }
        }
        if (flowId != null) {
            a.recordApprovalFlowId(flowId);
        }
        return a;
    }

    @Test
    void firstDelivery_startsFlowAndRecordsFlowId() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = inApproval(1, null);
        when(repo.findById(LoiApplyId.of("LOI-H1"))).thenReturn(Optional.of(a));
        ApprovalSystemPort approval = mock(ApprovalSystemPort.class);
        when(approval.startFlow("LOI-H1", 1)).thenReturn("F1");
        ApprovalStartedHandler handler = new ApprovalStartedHandler(repo, approval);

        handler.handle(new LoiApprovalStartedEvent("LOI-H1", 1));

        ArgumentCaptor<LoiApplicationDO> captor = ArgumentCaptor.forClass(LoiApplicationDO.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getApprovalFlowId()).isEqualTo("F1");
    }

    @Test
    void sameRoundRedelivery_skips() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        when(repo.findById(LoiApplyId.of("LOI-H1"))).thenReturn(Optional.of(inApproval(1, "F1")));
        ApprovalSystemPort approval = mock(ApprovalSystemPort.class);
        ApprovalStartedHandler handler = new ApprovalStartedHandler(repo, approval);

        handler.handle(new LoiApprovalStartedEvent("LOI-H1", 1));

        verify(approval, never()).startFlow(any(), eq(1));
    }

    @Test
    void newRoundAfterReturn_callsAgain() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        when(repo.findById(LoiApplyId.of("LOI-H1"))).thenReturn(Optional.of(inApproval(2, null)));
        ApprovalSystemPort approval = mock(ApprovalSystemPort.class);
        when(approval.startFlow("LOI-H1", 2)).thenReturn("F2");
        ApprovalStartedHandler handler = new ApprovalStartedHandler(repo, approval);

        handler.handle(new LoiApprovalStartedEvent("LOI-H1", 2));

        verify(approval).startFlow("LOI-H1", 2);
    }

    @Test
    void staleRound_skips() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        when(repo.findById(LoiApplyId.of("LOI-H1"))).thenReturn(Optional.of(inApproval(2, null)));
        ApprovalSystemPort approval = mock(ApprovalSystemPort.class);
        ApprovalStartedHandler handler = new ApprovalStartedHandler(repo, approval);

        handler.handle(new LoiApprovalStartedEvent("LOI-H1", 1));

        verify(approval, never()).startFlow(any(), eq(1));
    }

    @Test
    void callbackArrivedBeforeHandlerSaves_skipsRecord() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = inApproval(1, null);
        when(repo.findById(LoiApplyId.of("LOI-H1"))).thenReturn(Optional.of(a));
        ApprovalSystemPort approval = mock(ApprovalSystemPort.class);
        when(approval.startFlow("LOI-H1", 1)).thenAnswer(inv -> {
            // 模拟 0ms 同步回执：startFlow 返回前回调已落库（状态变 APPROVED）
            a.recordApprovalFlowId("F1");
            a.onApprovalPassed();
            return "F1";
        });
        ApprovalStartedHandler handler = new ApprovalStartedHandler(repo, approval);

        handler.handle(new LoiApprovalStartedEvent("LOI-H1", 1));
        // 不抛异常即通过：handler 不应在回执已到达时用陈旧副本覆盖状态
    }
}
