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

    /**
     * 受理时"实际开户+入金"（跨产品共用入口）：
     * 账户不存在则按预开状态建档；幂等由领域服务兜底（已入金同金额重复调用直接返回，不再触外部）。
     * <p>
     * bizKey 为调用方业务键（保函传申请号、票据传请求号），作为中台幂等键组成部分透传给端口。
     */
    @Transactional
    public void openAndDeposit(String accountNo, String customerName, BigDecimal amount, String currency, String bizKey) {
        MarginAccountDO account = repository.findById(accountNo)
                .orElseGet(() -> MarginAccountDO.open(accountNo, customerName));
        domainService.openAndDeposit(account, amount, currency, bizKey);
        repository.save(account);
    }
}
