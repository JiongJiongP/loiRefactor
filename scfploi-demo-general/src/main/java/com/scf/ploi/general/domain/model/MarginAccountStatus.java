package com.scf.ploi.general.domain.model;

/**
 * 保证金账户状态：已预开（网银签约时由网银执行）→ 已开户 → 已入金（我方受理时经账户中台）。
 */
public enum MarginAccountStatus {

    PREOPENED,
    OPENED,
    DEPOSITED
}
