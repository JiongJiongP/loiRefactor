package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.application.channel.PreApplyNotifyAction;
import com.scf.ploi.demo.application.channel.PreApplyNotifyContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 渠道 A 通知（标准）：同步返回即可，仅记录操作流水（伪代码以日志演示，无额外外呼）。
 */
@Component
public class ChannelANotifyAction implements PreApplyNotifyAction {

    private static final Logger log = LoggerFactory.getLogger(ChannelANotifyAction.class);

    @Override
    public String channelCode() {
        return "CHANNEL_A";
    }

    @Override
    public void notify(PreApplyNotifyContext ctx) {
        log.info("[CHANNEL_A 标准通知] 预申请号={}, 动作={}, 状态={} —— 同步回执，无需额外外呼",
                ctx.getPreApply().getId().getValue(), ctx.getAction(), ctx.getPreApply().getStatus().name());
    }
}
