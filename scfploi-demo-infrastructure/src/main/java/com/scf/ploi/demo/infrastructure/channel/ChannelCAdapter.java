package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.channel.ChannelPreApplyAdapter;
import com.scf.ploi.demo.application.channel.StandardPreApplyCommand;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 渠道 C：报文同 A，另有 tradeMode 个性化字段——透传进 extra，由编排层扩展点 ChannelCExtPoint 校验。
 * <p>
 * 复用接口默认逻辑 {@link ChannelPreApplyAdapter#mapStandardFields} 完成标准字段归一，
 * 仅在归一结果上追加 tradeMode，避免重复实现标准字段映射。
 */
@Component
public class ChannelCAdapter implements ChannelPreApplyAdapter {

    @Override
    public String channelCode() {
        return "CHANNEL_C";
    }

    @Override
    public StandardPreApplyCommand normalize(L601RequestDTO raw) {
        StandardPreApplyCommand base = ChannelPreApplyAdapter.mapStandardFields(raw);
        Map<String, Object> extra = new HashMap<>();
        extra.put("tradeMode", ChannelPreApplyAdapter.readString(raw.getBody(), "tradeMode"));
        return new StandardPreApplyCommand(base.getChannelCode(), base.getChannelBizNo(),
                base.getCustomer(), base.getAmount(), base.getPeriod(), base.getGuaranteeType(),
                base.getAttachments(), base.getSigningElementNo(), extra);
    }
}
