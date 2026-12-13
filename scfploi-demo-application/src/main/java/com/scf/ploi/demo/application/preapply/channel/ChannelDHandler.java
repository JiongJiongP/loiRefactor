package com.scf.ploi.demo.application.preapply.channel;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** 渠道 D 在统一的 amount 字段中以万元计价。 */
@Component
public class ChannelDHandler implements ChannelPreApplyHandler {

    /** 登记渠道 D。 */
    @Override
    public String channelCode() {
        return "CHANNEL_D";
    }

    /** 先从万元换算为元，再由标准流程校验金额精度。 */
    @Override
    public BigDecimal interpretAmount(BigDecimal amount) {
        return amount.movePointRight(4);
    }
}
