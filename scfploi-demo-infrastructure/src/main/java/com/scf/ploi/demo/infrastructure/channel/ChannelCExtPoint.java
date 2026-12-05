package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.application.channel.ChannelExtPoint;
import com.scf.ploi.demo.application.channel.StandardPreApplyContext;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import org.springframework.stereotype.Component;

/**
 * 渠道 C 个性化插件（编排层扩展点）：落库前校验 tradeMode 必填，并把默认值补进上下文。
 * 其他渠道无此扩展点，走注册表 NOOP。
 */
@Component
public class ChannelCExtPoint implements ChannelExtPoint {

    @Override
    public String channelCode() {
        return "CHANNEL_C";
    }

    @Override
    public void beforeSave(StandardPreApplyContext ctx) {
        Object tradeMode = ctx.getCommand().getExtra().get("tradeMode");
        if (tradeMode == null || String.valueOf(tradeMode).trim().isEmpty()) {
            throw new BusinessException(ErrorCode.TRADE_MODE_REQUIRED,
                    "CHANNEL_C 必须提供 tradeMode");
        }
        ctx.getExt().put("tradeMode", tradeMode);
    }
}
