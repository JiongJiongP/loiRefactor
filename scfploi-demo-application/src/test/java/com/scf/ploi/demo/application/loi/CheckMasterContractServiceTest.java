package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.Channel;
import com.scf.ploi.demo.domain.loi.model.JobQueryResult;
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

import java.time.LocalDate;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CheckMasterContractServiceTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    private LoiApplicationDO mcGenerating() {
        LoiApplicationDO a = LoiApplicationDO.submit(LoiApplyId.of("LOI-C1"),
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
        return a;
    }

    @Test
    void querySuccess_movesToMcReadyWithContractNo() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = mcGenerating();
        when(repo.findByStatus(ApplyStatus.MC_GENERATING)).thenReturn(Collections.singletonList(a));
        JobSystemPort job = mock(JobSystemPort.class);
        when(job.queryStatus("LOI-C1", a.getJobRequestId()))
                .thenReturn(JobQueryResult.success("MC-1"));
        CheckMasterContractService svc = new CheckMasterContractService(repo, job, mock(OperationLogPort.class));

        int processed = svc.checkAll();

        assertThat(processed).isEqualTo(1);
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.MC_READY);
        assertThat(a.getMasterContractNo()).isEqualTo("MC-1");
        verify(repo).save(a);
    }

    @Test
    void queryFailed_movesToMcFailed() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = mcGenerating();
        when(repo.findByStatus(ApplyStatus.MC_GENERATING)).thenReturn(Collections.singletonList(a));
        JobSystemPort job = mock(JobSystemPort.class);
        when(job.queryStatus("LOI-C1", a.getJobRequestId()))
                .thenReturn(JobQueryResult.failed("生成失败"));
        CheckMasterContractService svc = new CheckMasterContractService(repo, job, mock(OperationLogPort.class));

        svc.checkAll();

        assertThat(a.getStatus()).isEqualTo(ApplyStatus.MC_FAILED);
    }

    @Test
    void processingResult_keepsStatus() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = mcGenerating();
        when(repo.findByStatus(ApplyStatus.MC_GENERATING)).thenReturn(Collections.singletonList(a));
        JobSystemPort job = mock(JobSystemPort.class);
        when(job.queryStatus("LOI-C1", a.getJobRequestId())).thenReturn(JobQueryResult.processing());
        CheckMasterContractService svc = new CheckMasterContractService(repo, job, mock(OperationLogPort.class));

        svc.checkAll();

        assertThat(a.getStatus()).isEqualTo(ApplyStatus.MC_GENERATING);
        verify(repo, never()).save(any(LoiApplicationDO.class));
    }

    @Test
    void mcFailed_notReprocessed() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        when(repo.findByStatus(ApplyStatus.MC_GENERATING)).thenReturn(Collections.emptyList());
        JobSystemPort job = mock(JobSystemPort.class);
        CheckMasterContractService svc = new CheckMasterContractService(repo, job, mock(OperationLogPort.class));

        int processed = svc.checkAll();

        assertThat(processed).isZero();
        verify(job, never()).queryStatus(any(), any());
    }
}
