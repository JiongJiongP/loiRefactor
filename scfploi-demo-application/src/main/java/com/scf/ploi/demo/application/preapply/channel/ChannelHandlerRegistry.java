package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.validator.StandardPreApplyValidator;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 每笔申请只选择一次处理器，公共预处理和个性化处理使用同一渠道约定。 */
@Component
public class ChannelHandlerRegistry {

    /** 以接入方编码为键，避免新增渠道时修改管道分支。 */
    private final Map<String, ChannelPreApplyHandler> handlers = new HashMap<>();

    /** 同一渠道只能有一套处理流程，重复登记时在启动阶段暴露配置错误。 */
    public ChannelHandlerRegistry(List<ChannelPreApplyHandler> handlerList) {
        for (ChannelPreApplyHandler handler : handlerList) {
            String code = handler.channelCode();
            if (handlers.putIfAbsent(code, handler) != null) {
                throw new IllegalStateException("重复登记预申请渠道：" + code);
            }
        }
    }

    /** 先校验路由字段，未登记的渠道在标准化和外呼前直接拒绝。 */
    public ChannelPreApplyHandler resolve(PreApplyCommand input) {
        StandardPreApplyValidator.validateChannel(input);
        ChannelPreApplyHandler handler = handlers.get(input.getChannelCode());
        if (handler == null) {
            throw new BusinessException(ErrorCode.CHANNEL_UNSUPPORTED, "未注册的接入方编码：" + input.getChannelCode());
        }
        return handler;
    }
}
