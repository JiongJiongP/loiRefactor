package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.channel.ChannelPreApplyAdapter;
import com.scf.ploi.demo.application.channel.StandardPreApplyCommand;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 渠道 C：报文同 A，另有 tradeMode 个性化字段——透传进 extra，由编排层扩展点 ChannelCExtPoint 校验。
 */
@Component
public class ChannelCAdapter implements ChannelPreApplyAdapter {

    @Override
    public String channelCode() {
        return "CHANNEL_C";
    }

    @Override
    public StandardPreApplyCommand toStandard(L601RequestDTO raw) {
        StandardPreApplyCommand base = new ChannelAAdapter().toStandard(raw);
        Map<String, Object> extra = new HashMap<>();
        extra.put("tradeMode", str(raw.getBody(), "tradeMode"));
        return new StandardPreApplyCommand(base.getChannelCode(), base.getChannelBizNo(),
                base.getCustomer(), base.getAmount(), base.getPeriod(), base.getGuaranteeType(),
                base.getAttachments(), base.getSigningElementNo(), extra);
    }

    private String str(Map<String, Object> b, String key) {
        Object v = b.get(key);
        return v == null ? null : String.valueOf(v);
    }
}
