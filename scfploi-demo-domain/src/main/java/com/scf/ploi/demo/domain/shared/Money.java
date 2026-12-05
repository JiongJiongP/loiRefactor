package com.scf.ploi.demo.domain.shared;

import lombok.Value;

import java.math.BigDecimal;

/**
 * 金额值对象（金额 + 币种）。领域值对象不叫 XxxVO（与生产的"视图对象"重名，见命名约定）。
 */
@Value
public class Money {

    BigDecimal amount;
    String currency;

    public static Money of(String amount, String currency) {
        BigDecimal amt = new BigDecimal(amount);
        if (amt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "金额必须大于 0：" + amount);
        }
        if (currency == null || currency.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "币种不能为空");
        }
        return new Money(amt, currency);
    }

    public static Money of(BigDecimal amount, String currency) {
        return of(amount.toPlainString(), currency);
    }
}
