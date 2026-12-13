package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.application.channel.PreApplyNotifyAction;
import com.scf.ploi.demo.application.channel.PreApplyNotifyContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 渠道 C 通知（差异化）：写入消息队列供下游订阅（伪代码以日志模拟 MQ 投递）。
 */
@Component
public class ChannelCNotifyAction implements PreApplyNotifyAction {

    private static final Logger log = LoggerFactory.getLogger(ChannelCNotifyAction.class);

    @Override
    public String channelCode() {
        return "CHANNEL_C";
    }

    @Override
    public void notify(PreApplyNotifyContext ctx) {
        // 伪代码：真实实现发送 MQ 消息；此处以日志输出演示差异化逻辑
        log.info("[CHANNEL_C 差异化通知] 发送 MQ 消息 -> topic=pre-apply-c，预申请号={}, 状态={}, 动作={}",
                ctx.getPreApply().getId().getValue(), ctx.getPreApply().getStatus().name(), ctx.getAction());
    }
}
