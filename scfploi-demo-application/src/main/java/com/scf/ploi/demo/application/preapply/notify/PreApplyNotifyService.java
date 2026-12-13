package com.scf.ploi.demo.application.preapply.notify;

import com.scf.ploi.demo.application.preapply.service.SavePreApplicationService;
import org.springframework.stereotype.Service;

/** 预申请保存成功后，按接入方的注册情况分发额外回执。 */
@Service
public class PreApplyNotifyService {

    /** 仅收集需要额外通知的接入方实现。 */
    private final PreApplyNotifyRegistry notifyRegistry;

    /** 注入通知注册表，通知策略独立于渠道业务处理器。 */
    public PreApplyNotifyService(PreApplyNotifyRegistry notifyRegistry) {
        this.notifyRegistry = notifyRegistry;
    }

    /** 以已保存聚合的渠道编码路由，匹配到通知动作后才构建通知上下文。 */
    public void notifyIfRequired(SavePreApplicationService.Result result) {
        String channelCode = result.getPreApply().getChannelCode();
        notifyRegistry.find(channelCode)
                .ifPresent(action -> action.notify(result.toNotifyContext()));
    }
}
