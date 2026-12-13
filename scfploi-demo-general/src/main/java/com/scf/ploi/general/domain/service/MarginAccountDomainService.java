package com.scf.ploi.general.domain.service;

import com.scf.ploi.general.domain.BusinessException;
import com.scf.ploi.general.domain.ErrorCode;
import com.scf.ploi.general.domain.model.MarginAccountDO;
import com.scf.ploi.general.domain.model.MarginAccountStatus;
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

    public void openAndDeposit(MarginAccountDO account, BigDecimal amount, String currency, String bizKey) {
        // 入口校验：bill 等共享入口透传外部报文，共享上下文必须自守边界，
        // 否则负数/空币种会一路打到账户中台并落库。
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "入金金额必须大于 0");
        }
        if (currency == null || currency.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "币种不能为空");
        }
        if (account.getStatus() == MarginAccountStatus.DEPOSITED) {
            if (account.getDepositAmount() != null && account.getDepositAmount().compareTo(amount) == 0) {
                return; // 幂等：已入金同金额重复调用直接返回，不再触外部
            }
            throw new BusinessException(ErrorCode.MARGIN_STATE_ILLEGAL,
                    "账户已入金，入金金额不一致：" + account.getAccountNo());
        }
        if (account.getStatus() == MarginAccountStatus.PREOPENED) {
            platform.openAccount(account.getAccountNo(), account.getCustomerName(), bizKey);
            account.opened();
        }
        platform.deposit(account.getAccountNo(), amount, currency, bizKey);
        account.deposited(amount, currency);
    }
}
