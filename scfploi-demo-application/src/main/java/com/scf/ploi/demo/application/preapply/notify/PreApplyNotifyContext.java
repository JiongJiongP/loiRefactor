package com.scf.ploi.demo.application.preapply.notify;

import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import lombok.Value;

/**
 * 通知上下文：落库结果 + 本次动作（PRE_APPLY / PRE_APPLY_REPUSH）。
 * 承载各接入方通知所需的统一入参；后续扩展通知字段不改 {@link PreApplyNotifyAction#notify} 签名。
 */
@Value
public class PreApplyNotifyContext {

    /** 已提交保存的预申请。 */
    PreApplicationDO preApply;
    /** 本次保存对应的审计动作。 */
    String action;
}
