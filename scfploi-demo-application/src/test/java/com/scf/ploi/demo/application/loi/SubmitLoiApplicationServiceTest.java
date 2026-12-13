package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.api.dto.SubmitLoiApplicationRequestDTO;
import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplyStatus;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import com.scf.ploi.general.application.SigningElementAppService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SubmitLoiApplicationServiceTest {

    private SubmitLoiApplicationRequestDTO req() {
        SubmitLoiApplicationRequestDTO r = new SubmitLoiApplicationRequestDTO();
        r.setCustomerNo("C001");
        r.setCustomerName("客户A");
        r.setAmount("100000");
        r.setCurrency("CNY");
        r.setStartDate("2026-12-01");
        r.setEndDate("2027-12-01");
        r.setGuaranteeType("履约保函");
        r.setChannel("EBANK");
        r.setSigningElementNo("SE001");
        r.setMarginAccountNo("MA001");
        return r;
    }

    private PreApplicationDO confirmed(String preApplyNo) {
        PreApplicationDO p = PreApplicationDO.apply(PreApplyId.of(preApplyNo), "CHANNEL_A", "BIZ-1",
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Collections.emptyList(), "SE001");
        p.reviewPassed(Operator.system());
        return p;
    }

    @Test
    void submit_withPreApplyNo_marksPreApplyUsed() {
        LoiApplicationRepository loiRepo = mock(LoiApplicationRepository.class);
        PreApplicationRepository preRepo = mock(PreApplicationRepository.class);
        PreApplicationDO pre = confirmed("PRE-S1");
        when(preRepo.findById(PreApplyId.of("PRE-S1"))).thenReturn(Optional.of(pre));
        SigningElementAppService signing = mock(SigningElementAppService.class);
        when(signing.exists("SE001")).thenReturn(true);
        SubmitLoiApplicationService svc = new SubmitLoiApplicationService(
                loiRepo, preRepo, signing, mock(OperationLogPort.class));

        SubmitLoiApplicationRequestDTO r = req();
        r.setPreApplyNo("PRE-S1");
        svc.submit(r);

        assertThat(pre.getStatus()).isEqualTo(PreApplyStatus.USED);
        assertThat(pre.getUsedByApplyNo()).isNotNull();
        verify(preRepo).save(pre);
        verify(loiRepo).save(any(LoiApplicationDO.class));
    }

    @Test
    void submit_preApplyNotConfirmed_throws() {
        LoiApplicationRepository loiRepo = mock(LoiApplicationRepository.class);
        PreApplicationRepository preRepo = mock(PreApplicationRepository.class);
        PreApplicationDO pending = PreApplicationDO.apply(PreApplyId.of("PRE-S2"), "CHANNEL_A", "BIZ-2",
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Collections.emptyList(), "SE001");
        when(preRepo.findById(PreApplyId.of("PRE-S2"))).thenReturn(Optional.of(pending));
        SigningElementAppService signing = mock(SigningElementAppService.class);
        when(signing.exists("SE001")).thenReturn(true);
        SubmitLoiApplicationService svc = new SubmitLoiApplicationService(
                loiRepo, preRepo, signing, mock(OperationLogPort.class));

        SubmitLoiApplicationRequestDTO r = req();
        r.setPreApplyNo("PRE-S2");

        assertThatThrownBy(() -> svc.submit(r))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        verify(loiRepo, never()).save(any(LoiApplicationDO.class));
    }

    @Test
    void submit_customerMismatch_throws() {
        LoiApplicationRepository loiRepo = mock(LoiApplicationRepository.class);
        PreApplicationRepository preRepo = mock(PreApplicationRepository.class);
        when(preRepo.findById(PreApplyId.of("PRE-S3"))).thenReturn(Optional.of(confirmed("PRE-S3")));
        SigningElementAppService signing = mock(SigningElementAppService.class);
        when(signing.exists("SE001")).thenReturn(true);
        SubmitLoiApplicationService svc = new SubmitLoiApplicationService(
                loiRepo, preRepo, signing, mock(OperationLogPort.class));

        SubmitLoiApplicationRequestDTO r = req();
        r.setPreApplyNo("PRE-S3");
        r.setCustomerNo("C999"); // 与预申请客户不一致

        assertThatThrownBy(() -> svc.submit(r))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("CUSTOMER_MISMATCH");
    }

    @Test
    void submit_missingMarginAccountNo_throws() {
        LoiApplicationRepository loiRepo = mock(LoiApplicationRepository.class);
        PreApplicationRepository preRepo = mock(PreApplicationRepository.class);
        SigningElementAppService signing = mock(SigningElementAppService.class);
        when(signing.exists("SE001")).thenReturn(true);
        SubmitLoiApplicationService svc = new SubmitLoiApplicationService(
                loiRepo, preRepo, signing, mock(OperationLogPort.class));

        SubmitLoiApplicationRequestDTO r = req();
        r.setMarginAccountNo(null);

        // 缺失保证金账号必须入口拦截：否则受理 NPE 且单据永久卡死 SUBMITTED
        assertThatThrownBy(() -> svc.submit(r))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        verify(loiRepo, never()).save(any(LoiApplicationDO.class));
    }

    @Test
    void submit_unknownChannel_throws() {
        LoiApplicationRepository loiRepo = mock(LoiApplicationRepository.class);
        PreApplicationRepository preRepo = mock(PreApplicationRepository.class);
        SigningElementAppService signing = mock(SigningElementAppService.class);
        when(signing.exists("SE001")).thenReturn(true);
        SubmitLoiApplicationService svc = new SubmitLoiApplicationService(
                loiRepo, preRepo, signing, mock(OperationLogPort.class));

        SubmitLoiApplicationRequestDTO r = req();
        r.setChannel("NOT_A_CHANNEL");

        assertThatThrownBy(() -> svc.submit(r))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
    }

    @Test
    void submit_signingElementMissing_throws() {
        LoiApplicationRepository loiRepo = mock(LoiApplicationRepository.class);
        PreApplicationRepository preRepo = mock(PreApplicationRepository.class);
        SigningElementAppService signing = mock(SigningElementAppService.class);
        when(signing.exists("SE001")).thenReturn(false);
        SubmitLoiApplicationService svc = new SubmitLoiApplicationService(
                loiRepo, preRepo, signing, mock(OperationLogPort.class));

        assertThatThrownBy(() -> svc.submit(req()))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("SIGNING_ELEMENT_MISSING");
    }

    @Test
    void submit_withoutPreApplyNo_createsSubmitted() {
        LoiApplicationRepository loiRepo = mock(LoiApplicationRepository.class);
        AtomicReference<LoiApplicationDO> saved = new AtomicReference<>();
        org.mockito.Mockito.doAnswer(inv -> {
            saved.set(inv.getArgument(0));
            return null;
        }).when(loiRepo).save(any(LoiApplicationDO.class));
        PreApplicationRepository preRepo = mock(PreApplicationRepository.class);
        SigningElementAppService signing = mock(SigningElementAppService.class);
        when(signing.exists("SE001")).thenReturn(true);
        SubmitLoiApplicationService svc = new SubmitLoiApplicationService(
                loiRepo, preRepo, signing, mock(OperationLogPort.class));

        com.scf.ploi.demo.domain.loi.model.LoiApplyId id = svc.submit(req());

        assertThat(id.getValue()).startsWith("LOI");
        assertThat(saved.get().getStatus()).isEqualTo(ApplyStatus.SUBMITTED);
        assertThat(saved.get().getPreApplyNo()).isNull();
        assertThat(saved.get().getMarginAccount().getAccountNo()).isEqualTo("MA001");
    }
}
