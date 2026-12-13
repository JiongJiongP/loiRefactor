package com.scf.ploi.general.application;

import com.scf.ploi.general.domain.model.MarginAccountDO;
import com.scf.ploi.general.domain.model.MarginAccountStatus;
import com.scf.ploi.general.domain.port.MarginAccountRepository;
import com.scf.ploi.general.domain.port.MarginMiddlePlatformPort;
import com.scf.ploi.general.domain.service.MarginAccountDomainService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MarginAppServiceTest {

    @Test
    void openAndDeposit_newAccount_createsAndDeposits() {
        MarginAccountRepository repo = mock(MarginAccountRepository.class);
        when(repo.findById("MA001")).thenReturn(Optional.empty());
        MarginAppService svc = new MarginAppService(repo,
                new MarginAccountDomainService(mock(MarginMiddlePlatformPort.class)));

        svc.openAndDeposit("MA001", "客户A", new BigDecimal("100000"), "CNY", "BIZ1");

        ArgumentCaptor<MarginAccountDO> captor = ArgumentCaptor.forClass(MarginAccountDO.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(MarginAccountStatus.DEPOSITED);
        assertThat(captor.getValue().getAccountNo()).isEqualTo("MA001");
    }
}
