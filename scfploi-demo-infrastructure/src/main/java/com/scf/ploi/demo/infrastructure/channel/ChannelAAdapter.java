package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.application.channel.ChannelPreApplyAdapter;
import org.springframework.stereotype.Component;

/**
 * 渠道 A：标准报文，字段直映。
 * <p>
 * 无渠道差异，故不重写 {@link #normalize}，自动 fallback 到接口默认逻辑
 * {@link ChannelPreApplyAdapter#mapStandardFields}（演示"未实现自定义差异时走默认逻辑"）。
 */
@Component
public class ChannelAAdapter implements ChannelPreApplyAdapter {

    @Override
    public String channelCode() {
        return "CHANNEL_A";
    }
}
