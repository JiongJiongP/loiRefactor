package com.scf.ploi.demo.application.preapply.channel;

import org.springframework.stereotype.Component;

/** 渠道 E 使用统一的数字、日期和附件字段。 */
@Component
public class ChannelEHandler implements ChannelPreApplyHandler {

    /** 登记渠道 E。 */
    @Override
    public String channelCode() {
        return "CHANNEL_E";
    }
}
