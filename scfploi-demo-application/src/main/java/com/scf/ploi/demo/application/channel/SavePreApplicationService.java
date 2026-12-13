package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import lombok.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** 在 L601 管道事务内处理标准预申请的首次推送、重推和审计。 */
@Component
class SavePreApplicationService {

    private final PreApplicationRepository repository;
    private final OperationLogPort operationLog;

    /** 注入负责保存聚合和记录操作流水的端口。 */
    SavePreApplicationService(PreApplicationRepository repository, OperationLogPort operationLog) {
        this.repository = repository;
        this.operationLog = operationLog;
    }

    /** 保存已通过校验的标准命令，返回预申请及其审计动作，供后续渠道通知使用。 */
    Result save(StandardPreApplyCommand command) {
        String channelCode = command.getChannelCode();
        String channelBizNo = command.getChannelBizNo();
        // 渠道编码加渠道流水号唯一定位一笔预申请，不同渠道可使用相同流水号。
        Optional<PreApplicationDO> existing = repository.findByChannelBizNo(channelCode, channelBizNo);

        // 已有记录沿用申请编号，由聚合判断能否重推。首次推送生成新编号。
        PreApplicationDO preApply;
        String action;
        if (existing.isPresent()) {
            preApply = existing.get();
            preApply.repush(command.getCustomer(), command.getAmount(), command.getPeriod(),
                    command.getGuaranteeType(), command.getAttachments(), command.getSigningElementNo());
            action = "PRE_APPLY_REPUSH";
        } else {
            preApply = PreApplicationDO.apply(PreApplyId.next(), channelCode, channelBizNo,
                    command.getCustomer(), command.getAmount(), command.getPeriod(),
                    command.getGuaranteeType(), command.getAttachments(), command.getSigningElementNo());
            action = "PRE_APPLY";
        }

        try {
            repository.save(preApply);
        } catch (DataIntegrityViolationException e) {
            // 同一渠道流水号并发首推时，由 uk_channel_biz 拦截重复插入。
            throw new BusinessException(ErrorCode.DUPLICATE_PUSH, "渠道流水号重复推送（并发）：" + channelBizNo);
        }

        // 以系统操作员身份写审计，渠道通知使用同一个动作标识。
        Operator operator = Operator.system();
        operationLog.record(operator.getOperatorId(), operator.getOperatorName(),
                action, preApply.getId().getValue(), "渠道：" + channelCode);
        return new Result(preApply, action);
    }

    /**
     * 已写入的预申请及动作标识。
     * 首推使用 PRE_APPLY，重推使用 PRE_APPLY_REPUSH。
     */
    @Value
    static class Result {
        PreApplicationDO preApply;
        String action;
    }
}
