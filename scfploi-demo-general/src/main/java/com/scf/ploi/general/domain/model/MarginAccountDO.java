package com.scf.ploi.general.domain.model;

import com.scf.ploi.general.domain.BusinessException;
import com.scf.ploi.general.domain.ErrorCode;
import lombok.Getter;

import java.math.BigDecimal;

/**
 * 保证金账户聚合（签约公共上下文）。
 * 分工（业务确认）：预开由网银执行、我方随正式报文接收账号；受理时我方调账户中台做实际开户、入金。
 */
@Getter
public class MarginAccountDO {

    private String accountNo;
    private String customerName;
    private MarginAccountStatus status;
    private BigDecimal depositAmount;
    private String currency;

    public static MarginAccountDO open(String accountNo, String customerName) {
        MarginAccountDO a = new MarginAccountDO();
        a.accountNo = accountNo;
        a.customerName = customerName;
        a.status = MarginAccountStatus.PREOPENED;
        return a;
    }

    /** 仓储回灌（不破坏状态封装的恢复路径）。 */
    public static MarginAccountDO rehydrate(String accountNo, String customerName, MarginAccountStatus status,
                                            BigDecimal depositAmount, String currency) {
        MarginAccountDO a = new MarginAccountDO();
        a.accountNo = accountNo;
        a.customerName = customerName;
        a.status = status;
        a.depositAmount = depositAmount;
        a.currency = currency;
        return a;
    }

    public void opened() {
        guard(status == MarginAccountStatus.PREOPENED, "仅已预开状态可执行开户");
        this.status = MarginAccountStatus.OPENED;
    }

    public void deposited(BigDecimal amount, String currency) {
        guard(status == MarginAccountStatus.OPENED, "仅已开户状态可执行入金");
        this.depositAmount = amount;
        this.currency = currency;
        this.status = MarginAccountStatus.DEPOSITED;
    }

    private void guard(boolean ok, String message) {
        if (!ok) {
            throw new BusinessException(ErrorCode.MARGIN_STATE_ILLEGAL, message);
        }
    }
}
