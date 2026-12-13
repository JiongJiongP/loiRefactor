package com.scf.ploi.demo.application.preapply.service;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.application.preapply.PreApplyResultDTO;
import com.scf.ploi.demo.application.preapply.command.StandardPreApplyCommand;
import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.notify.PreApplyNotifyContext;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import lombok.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** 保存 L601 预申请，事务只覆盖查重、聚合迁移、写库和审计。 */
@Service
public class SavePreApplicationService {

    /** 按渠道业务流水号加载并保存聚合。 */
    private final PreApplicationRepository repository;
    /** 审计与聚合写入同一事务，任一失败则一起回滚。 */
    private final OperationLogPort operationLog;

    /** 注入负责保存聚合和记录操作流水的端口。 */
    public SavePreApplicationService(PreApplicationRepository repository, OperationLogPort operationLog) {
        this.repository = repository;
        this.operationLog = operationLog;
    }

    /** 在独立的 Spring 服务上开启保存事务，领域聚合只接收业务字段和处理完成的附件。 */
    @Transactional
    public Result save(PreApplyContext context) {
        StandardPreApplyCommand command = context.getCommand();
        List<Attachment> attachments = context.attachmentsForSave();
        String channelCode = command.getChannelCode();
        String channelBizNo = command.getChannelBizNo();
        // 渠道编码加渠道流水号唯一定位一笔预申请，不同渠道可使用相同流水号。
        Optional<PreApplicationDO> existing = repository.findByChannelBizNo(channelCode, channelBizNo);

        // 已有记录沿用申请编号，重推成功后记录本次申请时间。首次推送生成新编号。
        PreApplicationDO preApply;
        String action;
        if (existing.isPresent()) {
            preApply = existing.get();
            preApply.repush(command.getCustomer(), command.getAmount(), command.getPeriod(),
                    command.getGuaranteeType(), attachments, command.getSigningElementNo(),
                    command.getApplicationTime());
            action = "PRE_APPLY_REPUSH";
        } else {
            preApply = PreApplicationDO.apply(PreApplyId.next(), channelCode, channelBizNo,
                    command.getCustomer(), command.getAmount(), command.getPeriod(),
                    command.getGuaranteeType(), attachments, command.getSigningElementNo(),
                    command.getApplicationTime());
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
        // 仅记录资料补充情况，外部客户身份和下载临时标识不进入审计。
        String remark = "渠道：" + channelCode;
        if (context.getPartnerBasicInfo() != null) {
            remark += "，已补充接入方基本信息";
        }
        operationLog.record(operator.getOperatorId(), operator.getOperatorName(),
                action, preApply.getId().getValue(), remark);
        return new Result(preApply, action);
    }

    /**
     * 已写入的预申请及动作标识。
     * 首推使用 PRE_APPLY，重推使用 PRE_APPLY_REPUSH。
     */
    @Value
    public static class Result {
        /** 首推新建或重推后的聚合。 */
        PreApplicationDO preApply;
        /** 与操作流水一致的动作。 */
        String action;

        /** 根据保存结果构造通知，避免再次查库判断首推或重推。 */
        public PreApplyNotifyContext toNotifyContext() {
            return new PreApplyNotifyContext(preApply, action);
        }

        /** 接口仅返回预申请号和状态，客户与文件资料留在用例内部。 */
        public PreApplyResultDTO toResultDTO() {
            return new PreApplyResultDTO(preApply.getId().getValue(), preApply.getStatus().name());
        }
    }
}
