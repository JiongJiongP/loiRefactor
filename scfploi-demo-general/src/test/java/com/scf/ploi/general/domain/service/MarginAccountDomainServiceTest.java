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
        svc.openAndDeposit(account, new BigDecimal("100000"), "CNY");

        assertThat(account.getStatus()).isEqualTo(MarginAccountStatus.DEPOSITED);
        assertThat(account.getDepositAmount()).isEqualByComparingTo("100000");
        verify(port).openAccount("MA001", "客户A");
        verify(port).deposit("MA001", new BigDecimal("100000"), "CNY");
    }

    @Test
    void openAndDeposit_depositedAccount_sameAmount_isIdempotentNoop() {
        MarginMiddlePlatformPort port = mock(MarginMiddlePlatformPort.class);
        MarginAccountDomainService svc = new MarginAccountDomainService(port);

        MarginAccountDO account = MarginAccountDO.open("MA002", "客户A");
        svc.openAndDeposit(account, new BigDecimal("100000"), "CNY");
        svc.openAndDeposit(account, new BigDecimal("100000"), "CNY");

        assertThat(account.getStatus()).isEqualTo(MarginAccountStatus.DEPOSITED);
        verify(port).openAccount("MA002", "客户A");
        verify(port).deposit("MA002", new BigDecimal("100000"), "CNY");
    }
}
