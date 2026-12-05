package com.scf.ploi.general.domain.model;

import com.scf.ploi.general.domain.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarginAccountDOTest {

    @Test
    void openAndDeposit_mustFollowOrder() {
        MarginAccountDO a = MarginAccountDO.open("MA001", "客户A");
        assertThatThrownBy(() -> a.deposited(new BigDecimal("100000"), "CNY"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("MARGIN_STATE_ILLEGAL");
        a.opened();
        a.deposited(new BigDecimal("100000"), "CNY");
        assertThat(a.getStatus()).isEqualTo(MarginAccountStatus.DEPOSITED);
    }
}
