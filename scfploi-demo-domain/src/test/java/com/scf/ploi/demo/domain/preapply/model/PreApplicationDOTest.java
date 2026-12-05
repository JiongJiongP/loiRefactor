package com.scf.ploi.demo.domain.preapply.model;

import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PreApplicationDOTest {

    private static final DateRange PERIOD = DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1));

    private PreApplicationDO pending() {
        return PreApplicationDO.apply(PreApplyId.of("PRE1"), "CHANNEL_A", "BIZ001",
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                PERIOD, "履约保函",
                Collections.singletonList(new Attachment("合同.pdf", "http://img/1.pdf")),
                "SE001");
    }

    @Test
    void apply_createsPendingConfirm() {
        PreApplicationDO p = pending();
        assertThat(p.getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM);
        assertThat(p.getChannelBizNo()).isEqualTo("BIZ001");
    }

    @Test
    void reviewPassed_onlyFromPendingConfirm() {
        PreApplicationDO p = pending();
        p.reviewPassed(Operator.system());
        assertThat(p.getStatus()).isEqualTo(PreApplyStatus.CONFIRMED);
        assertThatThrownBy(() -> p.reviewPassed(Operator.system()))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
    }

    @Test
    void reviewRejected_onlyFromPendingConfirm() {
        PreApplicationDO p = pending();
        p.reviewRejected(Operator.system(), "材料不全");
        assertThat(p.getStatus()).isEqualTo(PreApplyStatus.RETURNED);
        assertThat(p.getReviewReason()).isEqualTo("材料不全");
    }

    @Test
    void repush_onlyFromReturned_confirmedThrows() {
        PreApplicationDO confirmed = pending();
        confirmed.reviewPassed(Operator.system());
        assertThatThrownBy(() -> confirmed.repush(new CustomerInfo("C001", "客户A"),
                Money.of("100000", "CNY"), PERIOD, "履约保函", Collections.emptyList(), "SE001"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");

        PreApplicationDO returned = pending();
        returned.reviewRejected(Operator.system(), "材料不全");
        returned.repush(new CustomerInfo("C001", "客户A"), Money.of("200000", "CNY"),
                PERIOD, "履约保函", Collections.emptyList(), "SE001");
        assertThat(returned.getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM);
        assertThat(returned.getAmount().getAmount()).isEqualByComparingTo("200000");
    }

    @Test
    void markUsed_onlyFromConfirmed() {
        PreApplicationDO p = pending();
        assertThatThrownBy(() -> p.markUsed("LOI1"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        p.reviewPassed(Operator.system());
        p.markUsed("LOI1");
        assertThat(p.getStatus()).isEqualTo(PreApplyStatus.USED);
        assertThat(p.getUsedByApplyNo()).isEqualTo("LOI1");
    }
}
