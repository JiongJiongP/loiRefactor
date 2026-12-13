package com.scf.ploi.demo.application.preapply.notify;

/**
 * 需要额外回执的接入方实现此接口并注册为 Spring 组件。
 * {@link PreApplyNotifyService} 在保存成功后按渠道分发，未注册时跳过通知。
 */
public interface PreApplyNotifyAction {

    /** 归属渠道编码（注册表路由键）。 */
    String channelCode();

    /** 通知动作：DEMO 以日志输出模拟真实外呼（回执 / MQ / 邮件等），生产替换为防腐层 port 调用。 */
    void notify(PreApplyNotifyContext ctx);
}
