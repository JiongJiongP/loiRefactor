package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;

import java.math.BigDecimal;

/** 接入方应用层处理器。仅声明渠道差异，共享能力由各实现按需注入。 */
public interface ChannelPreApplyHandler {

    /** 接入方编码，作为策略注册和分发的键。 */
    String channelCode();

    /** 将统一报文的金额换算为领域使用的主货币单位。默认已按主单位传入。 */
    default BigDecimal interpretAmount(BigDecimal amount) {
        return amount;
    }

    /** 专属下载替代通用下载，选择专属下载的接入方负责在处理阶段补齐材料。 */
    default boolean usesCustomDownload() {
        return false;
    }

    /** 使用公共上下文补充渠道专属资料，标准渠道无需额外处理。 */
    default void process(PreApplyContext context) {
        // 默认沿用标准预处理结果。
    }
}
