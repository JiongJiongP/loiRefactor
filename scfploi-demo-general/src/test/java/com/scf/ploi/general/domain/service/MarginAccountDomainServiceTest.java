package com.scf.ploi.general.domain.service;

import com.scf.ploi.general.domain.model.MarginAccountDO;
import com.scf.ploi.general.domain.model.MarginAccountStatus;
import com.scf.ploi.general.domain.port.MarginMiddlePlatformPort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MarginAccountDomainServiceTest {

    @Test
    void openAndDeposit_callsPlatformAndAdvancesStatus() {
        MarginMiddlePlatformPort port = mock(MarginMiddlePlatformPort.class);
        MarginAccountDomainService svc = new MarginAccountDomainService(port);

        MarginAccountDO account = MarginAccountDO.open("MA001", "客户A");
        svc.openAndDeposit(account, new BigDecimal("100000"), "CNY", "LOI1");

        assertThat(account.getStatus()).isEqualTo(MarginAccountStatus.DEPOSITED);
        assertThat(account.getDepositAmount()).isEqualByComparingTo("100000");
        verify(port).openAccount("MA001", "客户A", "LOI1");
        verify(port).deposit("MA001", new BigDecimal("100000"), "CNY", "LOI1");
    }

    @Test
    void openAndDeposit_depositedAccount_sameAmount_isIdempotentNoop() {
        MarginMiddlePlatformPort port = mock(MarginMiddlePlatformPort.class);
        MarginAccountDomainService svc = new MarginAccountDomainService(port);

        MarginAccountDO account = MarginAccountDO.open("MA002", "客户A");
        svc.openAndDeposit(account, new BigDecimal("100000"), "CNY", "LOI2");
        svc.openAndDeposit(account, new BigDecimal("100000"), "CNY", "LOI2");

        assertThat(account.getStatus()).isEqualTo(MarginAccountStatus.DEPOSITED);
        verify(port).openAccount("MA002", "客户A", "LOI2");
        verify(port).deposit("MA002", new BigDecimal("100000"), "CNY", "LOI2");
    }

    @Test
    void openAndDeposit_rejectsNonPositiveAmountOrBlankCurrency() {
        MarginMiddlePlatformPort port = mock(MarginMiddlePlatformPort.class);
        MarginAccountDomainService svc = new MarginAccountDomainService(port);
        MarginAccountDO account = MarginAccountDO.open("MA003", "客户A");

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> svc.openAndDeposit(account, new BigDecimal("-100"), "CNY", "LOI3"))
                .isInstanceOf(com.scf.ploi.general.domain.BusinessException.class)
                .extracting("code").isEqualTo("INVALID_PARAM");
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> svc.openAndDeposit(account, new BigDecimal("100"), "  ", "LOI3"))
                .isInstanceOf(com.scf.ploi.general.domain.BusinessException.class)
                .extracting("code").isEqualTo("INVALID_PARAM");
        assertThat(account.getStatus()).isEqualTo(MarginAccountStatus.PREOPENED);
    }
}
