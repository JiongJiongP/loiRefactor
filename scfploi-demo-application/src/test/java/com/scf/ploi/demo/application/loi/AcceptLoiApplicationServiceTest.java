package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.Channel;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.model.SigningElementRef;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.loi.port.RiskSystemPort;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import com.scf.ploi.general.application.MarginAppService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AcceptLoiApplicationServiceTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    private LoiApplicationDO submitted() {
        return LoiApplicationDO.submit(LoiApplyId.of("LOI-A1"),
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Channel.EBANK,
                new SigningElementRef("SE001"), new MarginAccountRef("MA001"), null);
    }

    @Test
    void accept_riskPassedAndMarginOk_statusAccepted() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        when(repo.findById(LoiApplyId.of("LOI-A1"))).thenReturn(Optional.of(submitted()));
        RiskSystemPort risk = mock(RiskSystemPort.class);
        when(risk.check(org.mockito.ArgumentMatchers.eq("LOI-A1"), any(CustomerInfo.class)))
                .thenReturn(RiskCheckResult.pass());
        MarginAppService margin = mock(MarginAppService.class);
        AcceptLoiApplicationService svc = new AcceptLoiApplicationService(
                repo, risk, margin, mock(OperationLogPort.class));

        svc.accept("LOI-A1", OP);

        verify(margin).openAndDeposit("MA001", "客户A", new BigDecimal("100000.00"), "CNY", "LOI-A1");
        org.mockito.ArgumentCaptor<LoiApplicationDO> captor = org.mockito.ArgumentCaptor.forClass(LoiApplicationDO.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(com.scf.ploi.demo.domain.loi.model.ApplyStatus.ACCEPTED);
    }

    @Test
    void accept_riskFailed_throwsAndStatusUnchanged() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = submitted();
        when(repo.findById(LoiApplyId.of("LOI-A1"))).thenReturn(Optional.of(a));
        RiskSystemPort risk = mock(RiskSystemPort.class);
        when(risk.check(org.mockito.ArgumentMatchers.eq("LOI-A1"), any(CustomerInfo.class)))
                .thenReturn(RiskCheckResult.fail("黑名单"));
        MarginAppService margin = mock(MarginAppService.class);
        AcceptLoiApplicationService svc = new AcceptLoiApplicationService(
                repo, risk, margin, mock(OperationLogPort.class));

        assertThatThrownBy(() -> svc.accept("LOI-A1", OP))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("RISK_FAILED");
        assertThat(a.getStatus()).isEqualTo(com.scf.ploi.demo.domain.loi.model.ApplyStatus.SUBMITTED);
        verify(margin, never()).openAndDeposit(any(), any(), any(), any(), any());
        verify(repo, never()).save(any(LoiApplicationDO.class));
    }

    @Test
    void accept_marginFailed_throwsAndStatusUnchanged() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = submitted();
        when(repo.findById(LoiApplyId.of("LOI-A1"))).thenReturn(Optional.of(a));
        RiskSystemPort risk = mock(RiskSystemPort.class);
        when(risk.check(org.mockito.ArgumentMatchers.eq("LOI-A1"), any(CustomerInfo.class)))
                .thenReturn(RiskCheckResult.pass());
        MarginAppService margin = mock(MarginAppService.class);
        // 真实链路：general 上下文抛自己的异常码，受理用例必须翻译为 MARGIN_FAILED
        org.mockito.Mockito.doThrow(new com.scf.ploi.general.domain.BusinessException(
                com.scf.ploi.general.domain.ErrorCode.MARGIN_DEPOSIT_FAILED, "入金失败"))
                .when(margin).openAndDeposit(any(), any(), any(), any(), any());
        AcceptLoiApplicationService svc = new AcceptLoiApplicationService(
                repo, risk, margin, mock(OperationLogPort.class));

        assertThatThrownBy(() -> svc.accept("LOI-A1", OP))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("MARGIN_FAILED");
        assertThat(a.getStatus()).isEqualTo(com.scf.ploi.demo.domain.loi.model.ApplyStatus.SUBMITTED);
        verify(repo, never()).save(any(LoiApplicationDO.class));
    }

    @Test
    void accept_alreadyAccepted_throwsWithoutExternalCalls() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = submitted();
        a.accept(OP, RiskCheckResult.pass());
        when(repo.findById(LoiApplyId.of("LOI-A1"))).thenReturn(Optional.of(a));
        RiskSystemPort risk = mock(RiskSystemPort.class);
        MarginAppService margin = mock(MarginAppService.class);
        AcceptLoiApplicationService svc = new AcceptLoiApplicationService(
                repo, risk, margin, mock(OperationLogPort.class));

        assertThatThrownBy(() -> svc.accept("LOI-A1", OP))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        verify(risk, never()).check(any(), any());
        verify(margin, never()).openAndDeposit(any(), any(), any(), any(), any());
    }
}
