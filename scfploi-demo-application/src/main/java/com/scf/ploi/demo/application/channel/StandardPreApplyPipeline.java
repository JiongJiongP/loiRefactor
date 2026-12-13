package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;

/**
 * L601 入站编排：渠道归一、标准校验、保存及渠道扩展。
 */
@Component
public class StandardPreApplyPipeline {

    private final ChannelResolver resolver;
    private final ChannelExtPointRegistry extPointRegistry;
    private final StandardPreApplyValidator validator;
    private final SavePreApplicationService saveService;
    private final PreApplyNotifyRegistry notifyRegistry;

    /** 装配 L601 的渠道路由、标准处理和渠道扩展。 */
    StandardPreApplyPipeline(ChannelResolver resolver, ChannelExtPointRegistry extPointRegistry,
                             StandardPreApplyValidator validator, SavePreApplicationService saveService,
                             PreApplyNotifyRegistry notifyRegistry) {
        this.resolver = resolver;
        this.extPointRegistry = extPointRegistry;
        this.validator = validator;
        this.saveService = saveService;
        this.notifyRegistry = notifyRegistry;
    }

    /** 处理一次 L601 推送，预申请写入和审计在同一事务中完成。 */
    @Transactional
    public PreApplyResultDTO execute(L601RequestDTO raw) {
        // 前置层按渠道解析原始报文，标准校验使用归一后的命令。
        StandardPreApplyCommand command = resolver.resolve(raw.getChannelCode()).normalize(raw);
        validator.validate(command);

        // 编排层执行渠道专属的保存前扩展，校验失败时到此结束。
        String channelCode = command.getChannelCode();
        ChannelExtPoint extension = extPointRegistry.get(channelCode);
        extension.beforeSave(new StandardPreApplyContext(command, new HashMap<>()));

        // 标准层按渠道流水号处理首推或重推，并记录本次动作。
        SavePreApplicationService.Result result = saveService.save(command);
        PreApplicationDO saved = result.getPreApply();

        // 写库和审计成功后，调用对应渠道的通知动作，再执行保存后扩展。此时事务尚未提交。
        notifyRegistry.get(channelCode).notify(new PreApplyNotifyContext(saved, result.getAction()));
        extension.afterCreated(saved);
        return new PreApplyResultDTO(saved.getId().getValue(), saved.getStatus().name());
    }
}
