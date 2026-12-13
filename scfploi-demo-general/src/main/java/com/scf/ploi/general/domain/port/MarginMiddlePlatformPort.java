package com.scf.ploi.general.domain.port;

import java.math.BigDecimal;

/**
 * 账户中台（保证金）防腐层端口：受理时的实际开户、入金。
 * mock 实现在 infrastructure；生产替换为真实中台调用（幂等键：保证金账号+申请号，见实施指南）。
 */
public interface MarginMiddlePlatformPort {

    /**
     * 实际开户（受理时调用）。
     * <p>
     * bizKey = 调用方业务键（保函传申请号、票据传请求号），与账号组成幂等键
     * （账号 + bizKey + 动作）：本地事务回滚后重试时，中台侧凭幂等键不重复开户/入金。
     */
    void openAccount(String accountNo, String customerName, String bizKey);

    /** 入金（失败抛异常由受理用例翻译，状态不动；已开户未入金账户需补偿挂起/销户）。 */
    void deposit(String accountNo, BigDecimal amount, String currency, String bizKey);
}
