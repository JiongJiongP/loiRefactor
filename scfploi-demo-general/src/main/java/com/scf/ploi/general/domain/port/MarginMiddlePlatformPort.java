package com.scf.ploi.general.domain.port;

import java.math.BigDecimal;

/**
 * 账户中台（保证金）防腐层端口：受理时的实际开户、入金。
 * mock 实现在 infrastructure；生产替换为真实中台调用（幂等键：保证金账号+申请号，见实施指南）。
 */
public interface MarginMiddlePlatformPort {

    void openAccount(String accountNo, String customerName);

    void deposit(String accountNo, BigDecimal amount, String currency);
}
