package com.scf.ploi.general.domain.service;

import com.scf.ploi.general.domain.model.MarginAccountDO;
import com.scf.ploi.general.domain.port.MarginMiddlePlatformPort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 保证金领域服务："开户+入金"——保函与票据共用同一份实现（痛点 3 的解法）。
 * 对外只经 {@link com.scf.ploi.general.application.MarginAppService} 暴露，跨产品不得直接触碰。
 */
@Component
public class MarginAccountDomainService {

    private final MarginMiddlePlatformPort platform;

    public MarginAccountDomainService(MarginMiddlePlatformPort platform) {
        this.platform = platform;
    }

    public void openAndDeposit(MarginAccountDO account, BigDecimal amount, String currency) {
        platform.openAccount(account.getAccountNo(), account.getCustomerName());
        account.opened();
        platform.deposit(account.getAccountNo(), amount, currency);
        account.deposited(amount, currency);
    }
}
