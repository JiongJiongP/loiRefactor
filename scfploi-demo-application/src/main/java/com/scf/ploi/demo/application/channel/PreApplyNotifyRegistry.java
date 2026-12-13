package com.scf.ploi.demo.application.channel;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 接入方通知注册表：按 channelCode 取通知动作，未注册回退 NOOP（默认空实现，fail-open）。
 * 与 {@link ChannelResolver} / {@link ChannelExtPointRegistry} 同构：Spring 注入所有实现，按路由键分发。
 */
@Component
public class PreApplyNotifyRegistry {

    private static final PreApplyNotifyAction NOOP = new PreApplyNotifyAction() {
        @Override
        public String channelCode() {
            return "NOOP";
        }

        @Override
        public void notify(PreApplyNotifyContext ctx) {
            // 未注册接入方：不通知
        }
    };

    private final Map<String, PreApplyNotifyAction> actions;

    public PreApplyNotifyRegistry(List<PreApplyNotifyAction> actionList) {
        Map<String, PreApplyNotifyAction> map = new HashMap<>();
        for (PreApplyNotifyAction a : actionList) {
            map.put(a.channelCode(), a);
        }
        this.actions = map;
    }

    public PreApplyNotifyAction get(String channelCode) {
        return actions.getOrDefault(channelCode, NOOP);
    }
}
