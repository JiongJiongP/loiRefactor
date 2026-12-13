package com.scf.ploi.demo.application.preapply;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplyStatus;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReviewPreApplicationServiceTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    private PreApplicationDO pending() {
        return PreApplicationDO.apply(PreApplyId.of("PRE-R1"), "CHANNEL_A", "BIZ-1",
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Collections.emptyList(), "SE001");
    }

    @Test
    void review_passed_confirmsStatus() {
        PreApplicationRepository repo = mock(PreApplicationRepository.class);
        when(repo.findById(PreApplyId.of("PRE-R1"))).thenReturn(Optional.of(pending()));
        ReviewPreApplicationService svc = new ReviewPreApplicationService(repo, mock(OperationLogPort.class));

        svc.review("PRE-R1", OP, true, null);

        verify(repo).save(any(PreApplicationDO.class));
    }

    @Test
    void review_rejected_setsReturnedAndReason() {
        PreApplicationRepository repo = mock(PreApplicationRepository.class);
        PreApplicationDO p = pending();
        when(repo.findById(PreApplyId.of("PRE-R1"))).thenReturn(Optional.of(p));
        ReviewPreApplicationService svc = new ReviewPreApplicationService(repo, mock(OperationLogPort.class));

        svc.review("PRE-R1", OP, false, "材料不全");

        assertThat(p.getStatus()).isEqualTo(PreApplyStatus.RETURNED);
        assertThat(p.getReviewReason()).isEqualTo("材料不全");
    }

    @Test
    void review_notFound_throws() {
        PreApplicationRepository repo = mock(PreApplicationRepository.class);
        when(repo.findById(PreApplyId.of("PRE-X"))).thenReturn(Optional.empty());
        ReviewPreApplicationService svc = new ReviewPreApplicationService(repo, mock(OperationLogPort.class));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> svc.review("PRE-X", OP, true, null))
                .isInstanceOf(com.scf.ploi.demo.domain.shared.BusinessException.class)
                .extracting("code").isEqualTo("DATA_NOT_FOUND");
    }

    @Test
    void review_missingPass_throws() {
        PreApplicationRepository repo = mock(PreApplicationRepository.class);
        when(repo.findById(PreApplyId.of("PRE-R1"))).thenReturn(Optional.of(pending()));
        ReviewPreApplicationService svc = new ReviewPreApplicationService(repo, mock(OperationLogPort.class));

        // 报文漏传 pass 必须报错，不得被静默当作驳回执行
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> svc.review("PRE-R1", OP, null, null))
                .isInstanceOf(com.scf.ploi.demo.domain.shared.BusinessException.class)
                .extracting("code").isEqualTo("INVALID_PARAM");
    }

    @Test
    void review_rejectWithoutReason_throws() {
        PreApplicationRepository repo = mock(PreApplicationRepository.class);
        when(repo.findById(PreApplyId.of("PRE-R1"))).thenReturn(Optional.of(pending()));
        ReviewPreApplicationService svc = new ReviewPreApplicationService(repo, mock(OperationLogPort.class));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> svc.review("PRE-R1", OP, false, "  "))
                .isInstanceOf(com.scf.ploi.demo.domain.shared.BusinessException.class)
                .extracting("code").isEqualTo("INVALID_PARAM");
    }
}
