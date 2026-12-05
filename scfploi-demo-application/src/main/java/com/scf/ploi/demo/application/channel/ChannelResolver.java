package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 渠道适配器注册表：按接入方编码分发（三板斧第一斧的路由点）。
 */
@Component
public class ChannelResolver {

    private final Map<String, ChannelPreApplyAdapter> adapters;

    public ChannelResolver(List<ChannelPreApplyAdapter> adapterList) {
        Map<String, ChannelPreApplyAdapter> map = new HashMap<>();
        for (ChannelPreApplyAdapter a : adapterList) {
            map.put(a.channelCode(), a);
        }
        this.adapters = map;
    }

    public ChannelPreApplyAdapter resolve(String channelCode) {
        ChannelPreApplyAdapter adapter = adapters.get(channelCode);
        if (adapter == null) {
            throw new BusinessException(ErrorCode.CHANNEL_UNSUPPORTED,
                    "未注册的接入方编码：" + channelCode);
        }
        return adapter;
    }
}
