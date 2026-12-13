package com.scf.ploi.demo.application.channel;

/**
 * 接入方通知动作接口（统一标准通知规范，适配器模式）。
 * <p>
 * 落库后按接入方分发通知，各接入方以独立实现类承载差异化通知逻辑；
 * 未注册接入方由 {@link PreApplyNotifyRegistry} 回退 NOOP（默认空实现，fail-open）。
 * 新增接入方通知 = 新增一个实现类，管道与既有实现零改动。
 */
public interface PreApplyNotifyAction {

    /** 归属渠道编码（注册表路由键）。 */
    String channelCode();

    /** 通知动作：DEMO 以日志输出模拟真实外呼（回执 / MQ / 邮件等），生产替换为防腐层 port 调用。 */
    void notify(PreApplyNotifyContext ctx);
}
