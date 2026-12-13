package com.scf.ploi.demo.application.preapply.spi;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 按扩展接口和渠道编码登记 Spring 组件。缺省行为由各标准步骤决定。 */
@Component
public class PreApplyExtensionRegistry {

    /** 按接口隔离同一渠道的不同能力，启动后只读。 */
    private final Map<Class<? extends PreApplyExtension>, Map<String, PreApplyExtension>> extensions = new HashMap<>();

    /** 显式列出允许替换或增强的步骤，一个实现也可提供多种能力。 */
    public PreApplyExtensionRegistry(List<PreApplyExtension> providers) {
        register(ChannelValidationExtension.class, providers);
        register(CustomerIdentityExtension.class, providers);
        register(CustomerRelationExtension.class, providers);
        register(AttachmentDownloadExtension.class, providers);
    }

    /** 每个渠道在同一步骤只能有一个实现，启动时拒绝冲突以免依赖装配顺序。 */
    private void register(Class<? extends PreApplyExtension> type, List<PreApplyExtension> providers) {
        Map<String, PreApplyExtension> byChannel = new HashMap<>();
        for (PreApplyExtension provider : providers) {
            if (!type.isInstance(provider)) {
                continue;
            }
            String code = provider.channelCode();
            if (byChannel.putIfAbsent(code, provider) != null) {
                throw new IllegalStateException("重复登记预申请扩展：" + type.getSimpleName() + " / " + code);
            }
        }
        extensions.put(type, byChannel);
    }

    /** 只匹配当前渠道，缺少实现时由调用方沿用公共逻辑或跳过可选步骤。 */
    public <T extends PreApplyExtension> Optional<T> find(Class<T> type, String channelCode) {
        return Optional.ofNullable(extensions.getOrDefault(type, Collections.emptyMap()).get(channelCode))
                .map(type::cast);
    }
}
