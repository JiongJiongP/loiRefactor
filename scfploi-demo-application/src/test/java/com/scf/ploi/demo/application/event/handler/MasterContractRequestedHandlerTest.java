package com.scf.ploi.demo.application.event.handler;

import com.scf.ploi.demo.domain.loi.event.MasterContractRequestedEvent;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.Channel;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.model.SigningElementRef;
import com.scf.ploi.demo.domain.loi.model.SupplementaryCreditInfo;
import com.scf.ploi.demo.domain.loi.port.JobSystemPort;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MasterContractRequestedHandlerTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    private LoiApplicationDO mcGenerating(boolean jobSubmitted) {
        LoiApplicationDO a = LoiApplicationDO.submit(LoiApplyId.of("LOI-H2"),
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Channel.EBANK,
                new SigningElementRef("SE001"), new MarginAccountRef("MA001"), null);
        a.accept(OP, RiskCheckResult.pass());
        a.confirmCreditInfo(OP, new SupplementaryCreditInfo("流动资金", "回款", "无"));
        a.startApproval(OP);
        a.recordApprovalFlowId("F1");
        a.onApprovalPassed();
        a.sendToWorkflow(OP);
        a.popEvents();
        if (jobSubmitted) {
            a.markJobSubmitted();
        }
        return a;
    }

    @Test
    void firstDelivery_submitsJobAndMarksSubmitted() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = mcGenerating(false);
        when(repo.findById(LoiApplyId.of("LOI-H2"))).thenReturn(Optional.of(a));
        JobSystemPort job = mock(JobSystemPort.class);
        MasterContractRequestedHandler handler = new MasterContractRequestedHandler(repo, job);

        String jobRequestId = a.getJobRequestId();
        handler.handle(new MasterContractRequestedEvent("LOI-H2", jobRequestId));

        verify(job).submit("LOI-H2", jobRequestId);
        ArgumentCaptor<LoiApplicationDO> captor = ArgumentCaptor.forClass(LoiApplicationDO.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().isJobSubmitted()).isTrue();
    }

    @Test
    void sameJobRequestIdRedelivery_skips() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = mcGenerating(true);
        when(repo.findById(LoiApplyId.of("LOI-H2"))).thenReturn(Optional.of(a));
        JobSystemPort job = mock(JobSystemPort.class);
        MasterContractRequestedHandler handler = new MasterContractRequestedHandler(repo, job);

        handler.handle(new MasterContractRequestedEvent("LOI-H2", a.getJobRequestId()));

        verify(job, never()).submit(any(), any());
    }

    @Test
    void staleJobRequestId_submitsAnyway() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = mcGenerating(true);
        when(repo.findById(LoiApplyId.of("LOI-H2"))).thenReturn(Optional.of(a));
        JobSystemPort job = mock(JobSystemPort.class);
        MasterContractRequestedHandler handler = new MasterContractRequestedHandler(repo, job);

        handler.handle(new MasterContractRequestedEvent("LOI-H2", "STALE-ID"));

        verify(job).submit("LOI-H2", "STALE-ID");
    }
}
