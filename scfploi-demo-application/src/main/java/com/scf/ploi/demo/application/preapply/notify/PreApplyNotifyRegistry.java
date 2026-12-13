package com.scf.ploi.demo.application.preapply.notify;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 按接入方编码索引可选的通知动作，未注册表示仅返回标准接口响应。 */
@Component
public class PreApplyNotifyRegistry {

    /** 以接入方编码索引通知动作。 */
    private final Map<String, PreApplyNotifyAction> actions;

    /** 启动时注册所有渠道通知实现。 */
    public PreApplyNotifyRegistry(List<PreApplyNotifyAction> actionList) {
        Map<String, PreApplyNotifyAction> map = new HashMap<>();
        for (PreApplyNotifyAction a : actionList) {
            map.put(a.channelCode(), a);
        }
        this.actions = map;
    }

    /** 未注册额外回执的渠道返回空，调用方直接跳过通知。 */
    public Optional<PreApplyNotifyAction> find(String channelCode) {
        return Optional.ofNullable(actions.get(channelCode));
    }
}
