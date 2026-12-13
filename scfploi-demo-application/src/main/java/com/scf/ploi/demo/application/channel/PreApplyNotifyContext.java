package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import lombok.Value;

/**
 * 通知上下文：落库结果 + 本次动作（PRE_APPLY / PRE_APPLY_REPUSH）。
 * 承载各接入方通知所需的统一入参；后续扩展通知字段不改 {@link PreApplyNotifyAction#notify} 签名。
 */
@Value
public class PreApplyNotifyContext {

    PreApplicationDO preApply;
    String action;
}
