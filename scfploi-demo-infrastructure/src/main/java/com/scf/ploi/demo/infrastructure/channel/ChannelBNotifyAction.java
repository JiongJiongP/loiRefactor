package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.application.channel.PreApplyNotifyAction;
import com.scf.ploi.demo.application.channel.PreApplyNotifyContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 渠道 B 通知（差异化）：向接入方推送异步回执（伪代码以日志模拟外呼 B 系统）。
 */
@Component
public class ChannelBNotifyAction implements PreApplyNotifyAction {

    private static final Logger log = LoggerFactory.getLogger(ChannelBNotifyAction.class);

    @Override
    public String channelCode() {
        return "CHANNEL_B";
    }

    @Override
    public void notify(PreApplyNotifyContext ctx) {
        // 伪代码：真实实现调用 B 系统回执接口；此处以日志输出演示差异化逻辑
        log.info("[CHANNEL_B 差异化通知] 推送异步回执 -> 外部系统B，预申请号={}, 渠道流水号={}, 动作={}",
                ctx.getPreApply().getId().getValue(), ctx.getPreApply().getChannelBizNo(), ctx.getAction());
    }
}
