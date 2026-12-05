package com.scf.ploi.demo.domain.shared;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValueObjectsTest {

    @Test
    void money_rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> Money.of("0", "CNY"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThatThrownBy(() -> Money.of("-1", "CNY"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThat(Money.of("100000", "CNY").getAmount()).isEqualByComparingTo("100000");
    }

    @Test
    void dateRange_rejectsStartAfterEnd() {
        assertThatThrownBy(() -> DateRange.of(LocalDate.of(2027, 1, 1), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
    }
}
