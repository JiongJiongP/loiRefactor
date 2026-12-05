package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplyStatus;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Optional;

/**
 * L601 三板斧管道（设计文档 §8）：
 * 前置层（渠道适配器吸收差异）→ 标准层（幂等检查/重推路由/构造聚合/落库）→ 编排层（扩展点挂个性化）。
 * 所有渠道共用这一条标准路径，if-else 只在适配器内部。
 */
@Component
public class StandardPreApplyPipeline {

    private final ChannelResolver resolver;
    private final ChannelExtPointRegistry extPointRegistry;
    private final PreApplicationRepository repository;
    private final OperationLogPort operationLog;

    public StandardPreApplyPipeline(ChannelResolver resolver, ChannelExtPointRegistry extPointRegistry,
                                    PreApplicationRepository repository, OperationLogPort operationLog) {
        this.resolver = resolver;
        this.extPointRegistry = extPointRegistry;
        this.repository = repository;
        this.operationLog = operationLog;
    }

    @Transactional
    public PreApplyResultDTO execute(L601RequestDTO raw) {
        // 【前置层】渠道差异 → 标准预申请模型
        StandardPreApplyCommand command = resolver.resolve(raw.getChannelCode()).toStandard(raw);

        // 【编排层】beforeSave 扩展点
        StandardPreApplyContext ctx = new StandardPreApplyContext(command, new HashMap<>());
        extPointRegistry.get(command.getChannelCode()).beforeSave(ctx);

        // 【标准层】幂等检查 + 新推/重推路由（guard 在聚合内）
        Optional<PreApplicationDO> existing =
                repository.findByChannelBizNo(command.getChannelCode(), command.getChannelBizNo());
        PreApplicationDO saved;
        String action;
        if (existing.isPresent()) {
            PreApplicationDO p = existing.get();
            if (p.getStatus() == PreApplyStatus.RETURNED) {
                p.repush(command.getCustomer(), command.getAmount(), command.getPeriod(),
                        command.getGuaranteeType(), command.getAttachments(), command.getSigningElementNo());
                saved = p;
                action = "PRE_APPLY_REPUSH";
            } else if (p.getStatus() == PreApplyStatus.PENDING_CONFIRM) {
                throw new BusinessException(ErrorCode.DUPLICATE_PUSH,
                        "待确认状态重复推送：" + command.getChannelBizNo());
            } else {
                throw new BusinessException(ErrorCode.ILLEGAL_STATE,
                        "已确认/已使用不允许重推：" + command.getChannelBizNo());
            }
        } else {
            saved = PreApplicationDO.apply(PreApplyId.next(), command.getChannelCode(),
                    command.getChannelBizNo(), command.getCustomer(), command.getAmount(),
                    command.getPeriod(), command.getGuaranteeType(), command.getAttachments(),
                    command.getSigningElementNo());
            action = "PRE_APPLY";
        }
        repository.save(saved);
        operationLog.record(Operator.system().getOperatorId(), Operator.system().getOperatorName(),
                action, saved.getId().getValue(), "渠道：" + command.getChannelCode());

        // 【编排层】afterCreated 扩展点
        extPointRegistry.get(command.getChannelCode()).afterCreated(saved);
        return new PreApplyResultDTO(saved.getId().getValue(), saved.getStatus().name());
    }
}
