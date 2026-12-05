package com.scf.ploi.general.infrastructure.mock;

import com.scf.ploi.general.domain.BusinessException;
import com.scf.ploi.general.domain.ErrorCode;
import com.scf.ploi.general.domain.port.MarginMiddlePlatformPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 账户中台 mock：可配置失败（demo.margin.fail=true 时入金失败，演示受理报错分支）。
 */
@Component
public class MockMarginMiddlePlatform implements MarginMiddlePlatformPort {

    private final MarginPlatformCallStore store;

    @Value("${demo.margin.fail:false}")
    private boolean fail;

    public MockMarginMiddlePlatform(MarginPlatformCallStore store) {
        this.store = store;
    }

    @Override
    public void openAccount(String accountNo, String customerName) {
        store.record("openAccount", accountNo);
    }

    @Override
    public void deposit(String accountNo, BigDecimal amount, String currency) {
        if (fail) {
            throw new BusinessException(ErrorCode.MARGIN_DEPOSIT_FAILED,
                    "账户中台入金失败（mock）：" + accountNo);
        }
        store.record("deposit", accountNo);
    }
}
