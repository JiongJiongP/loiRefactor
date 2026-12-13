package com.scf.ploi.demo.application.preapply;

import com.scf.ploi.demo.application.preapply.channel.ChannelHandlerRegistry;
import com.scf.ploi.demo.application.preapply.channel.ChannelPreApplyHandler;
import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.notify.PreApplyNotifyService;
import com.scf.ploi.demo.application.preapply.service.SavePreApplicationService;
import com.scf.ploi.demo.application.preapply.service.StandardPreApplyPrepareService;
import com.scf.ploi.demo.application.preapply.service.StandardPreApplyProcessService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** L601 预申请主流程。公共预处理与渠道处理共享本次上下文，数据库事务由保存服务开启。 */
@Component
@RequiredArgsConstructor
public class StandardPreApplyPipeline {

    /** 执行全渠道公共步骤并构建申请上下文。 */
    private final StandardPreApplyPrepareService prepareService;
    /** 一次选定本次请求的字段策略及渠道业务处理器。 */
    private final ChannelHandlerRegistry handlerRegistry;
    /** 渠道补充完成后，所有接入方都必须执行的标准处理。 */
    private final StandardPreApplyProcessService processService;
    /** 负责查重、状态迁移、持久化和审计。 */
    private final SavePreApplicationService saveService;
    /** 仅向需要额外回执的接入方分发保存结果。 */
    private final PreApplyNotifyService notifyService;

    /** 首推和重推共用相同顺序，任何保存前的失败都会阻止写库及通知。 */
    public PreApplyResultDTO execute(PreApplyCommand input) {
        // 公共预处理先准备上下文，渠道只编排各自需要的业务能力。
        ChannelPreApplyHandler handler = handlerRegistry.resolve(input);
        PreApplyContext context = prepareService.prepare(input, handler);

        // 接入方个性化业务处理，仍然使用context
        handler.process(context);

        // 公共后置处理
        processService.process(context);

        // 保存服务返回时写入和审计已提交，通知不占用保存事务。
        SavePreApplicationService.Result result = saveService.save(context);

        // 按需发送额外回执，所有渠道共用标准接口响应。
        notifyService.notifyIfRequired(result);
        return result.toResultDTO();
    }
}
