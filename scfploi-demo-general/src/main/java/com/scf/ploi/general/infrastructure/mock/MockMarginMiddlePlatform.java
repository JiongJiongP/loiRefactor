package com.scf.ploi.general.infrastructure.mock;

import com.scf.ploi.general.domain.BusinessException;
import com.scf.ploi.general.domain.ErrorCode;
import com.scf.ploi.general.domain.port.MarginMiddlePlatformPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 账户中台 mock：可配置失败（demo.margin.fail=true 时入金失败，演示受理报错分支）。
 * <p>
 * 幂等（演示生产正确的幂等键形态）：同一 账号+bizKey+动作 已成功过则直接返回，
 * 不再重复执行——对应"本地事务回滚、外部已生效"场景下重试不产生第二次副作用。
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
    public void openAccount(String accountNo, String customerName, String bizKey) {
        if (store.contains("openAccount", accountNo, bizKey)) {
            return; // 幂等重放：上次已开户成功，不再重复触达中台
        }
        store.record("openAccount", accountNo, bizKey);
    }

    @Override
    public void deposit(String accountNo, BigDecimal amount, String currency, String bizKey) {
        if (store.contains("deposit", accountNo, bizKey)) {
            return; // 幂等重放
        }
        if (fail) {
            throw new BusinessException(ErrorCode.MARGIN_DEPOSIT_FAILED,
                    "账户中台入金失败（mock）：" + accountNo);
        }
        store.record("deposit", accountNo, bizKey);
    }
}
