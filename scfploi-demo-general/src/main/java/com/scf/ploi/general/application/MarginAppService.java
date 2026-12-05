package com.scf.ploi.general.application;

import com.scf.ploi.general.domain.model.MarginAccountDO;
import com.scf.ploi.general.domain.port.MarginAccountRepository;
import com.scf.ploi.general.domain.service.MarginAccountDomainService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 保证金应用服务——跨产品共用入口：受理时"实际开户+入金"。
 */
@Component
public class MarginAppService {

    private final MarginAccountRepository repository;
    private final MarginAccountDomainService domainService;

    public MarginAppService(MarginAccountRepository repository, MarginAccountDomainService domainService) {
        this.repository = repository;
        this.domainService = domainService;
    }

    @Transactional
    public void openAndDeposit(String accountNo, String customerName, BigDecimal amount, String currency) {
        MarginAccountDO account = repository.findById(accountNo)
                .orElseGet(() -> MarginAccountDO.open(accountNo, customerName));
        domainService.openAndDeposit(account, amount, currency);
        repository.save(account);
    }
}
