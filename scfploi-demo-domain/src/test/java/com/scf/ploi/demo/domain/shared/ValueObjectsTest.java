package com.scf.ploi.demo.domain.shared;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValueObjectsTest {

    @Test
    void money_rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> Money.of("0", "CNY"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        assertThatThrownBy(() -> Money.of("-1", "CNY"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        assertThat(Money.of("100000", "CNY").getAmount()).isEqualByComparingTo("100000");
    }

    @Test
    void money_rejectsOverPrecisionAmount() {
        // 金额列 DECIMAL(18,2)：超过两位小数必须显式拒绝，不允许数据库静默舍入
        assertThatThrownBy(() -> Money.of("1000.005", "CNY"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        // 两位及以内小数合法（少位数会被补齐到 2 位，与列定义一致）
        assertThat(Money.of("1000.00", "CNY").getAmount()).isEqualByComparingTo("1000.00");
        assertThat(Money.of("1000", "CNY").getAmount()).isEqualByComparingTo("1000.00");
    }

    @Test
    void dateRange_rejectsStartAfterEnd() {
        assertThatThrownBy(() -> DateRange.of(LocalDate.of(2027, 1, 1), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
    }
}
