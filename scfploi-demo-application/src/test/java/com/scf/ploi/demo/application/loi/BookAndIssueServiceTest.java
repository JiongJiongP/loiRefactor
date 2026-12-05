package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.application.event.EventPublisher;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.Channel;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.model.SigningElementRef;
import com.scf.ploi.demo.domain.loi.port.CoreSystemPort;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 下柜用例：外部调用（核心系统）必须先于聚合 guard 被状态检查挡住（评审 F1 同型问题）。
 */
class BookAndIssueServiceTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    @Test
    void bookAndIssue_notMcReady_throwsWithoutCoreCall() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = LoiApplicationDO.submit(LoiApplyId.of("LOI-B1"),
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Channel.EBANK,
                new SigningElementRef("SE001"), new MarginAccountRef("MA001"), null);
        a.accept(OP, RiskCheckResult.pass()); // 仅 ACCEPTED，非 MC_READY
        when(repo.findById(LoiApplyId.of("LOI-B1"))).thenReturn(Optional.of(a));
        CoreSystemPort core = mock(CoreSystemPort.class);
        BookAndIssueService svc = new BookAndIssueService(
                repo, core, mock(EventPublisher.class), mock(OperationLogPort.class));

        assertThatThrownBy(() -> svc.bookAndIssue("LOI-B1", OP))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        verify(core, never()).bookAndIssue(any(), any(), any(), any(), any());
        org.assertj.core.api.Assertions.assertThat(a.getStatus()).isEqualTo(ApplyStatus.ACCEPTED);
    }
}
