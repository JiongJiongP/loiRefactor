package com.scf.ploi.demo.domain.shared;

import lombok.Value;

import java.math.BigDecimal;
import java.math.RoundingMode;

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
            throw new BusinessException(ErrorCode.INVALID_PARAM, "金额必须大于 0：" + amount);
        }
        if (currency == null || currency.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "币种不能为空");
        }
        // 金额列统一 DECIMAL(18,2)：超过两位小数的值会被数据库静默舍入（与客户提交值不一致），
        // 故在入口处显式拒绝，而不是让差异潜伏到落库之后。
        try {
            amt = amt.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "金额最多两位小数：" + amount);
        }
        return new Money(amt, currency);
    }

    public static Money of(BigDecimal amount, String currency) {
        return of(amount.toPlainString(), currency);
    }
}
