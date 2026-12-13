package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO;
import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Operator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 审批回执用例（审批流系统回调，四岗只建模三态）：通过 / 退回发起人 / 退回网银。
 * <p>
 * 防护（同一申请会合法产生多轮审批，回执存在迟到/重试）：
 * <ul>
 *   <li>轮次不匹配（回执回显 approvalRound ≠ 当前轮）→ 拒绝：上一轮回执不得驱动本轮状态；</li>
 *   <li>状态已离开审批中 → 视为结果已应用，幂等成功（回调重试不再报错、避免重试风暴）；</li>
 *   <li>flowId 不一致（聚合已回填其他实例号）→ 拒绝过期回执。</li>
 * </ul>
 * 残余竞态（聚合 flowId 尚未回填时收到旧轮回执且回执不带轮次）无法仅靠 flowId 防御，
 * 生产对接审批流系统必须让回执回显轮次或实例号。
 */
@Component
public class HandleApprovalCallbackService {

    private final LoiApplicationRepository repository;
    private final OperationLogPort operationLog;

    public HandleApprovalCallbackService(LoiApplicationRepository repository, OperationLogPort operationLog) {
        this.repository = repository;
        this.operationLog = operationLog;
    }

    @Transactional
    public void handle(String applyNo, ApprovalCallbackRequestDTO req) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo))
                .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                        "开立申请不存在：" + applyNo));

        if (req.getResult() == null) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "回执类型不能为空");
        }

        // ① 过期回执防护：回执回显的轮次与当前轮不一致 → 上一轮的迟到/重试回执，直接拒绝
        if (req.getApprovalRound() != null && req.getApprovalRound() != loi.getApprovalRound()) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE,
                    "过期审批回执（轮次不匹配，当前 " + loi.getApprovalRound()
                            + "，回执 " + req.getApprovalRound() + "）");
        }

        // ② 重复回执幂等：状态已离开审批中说明该轮结果已应用，回调重试直接返回成功
        if (loi.getStatus() != ApplyStatus.IN_APPROVAL) {
            return;
        }

        // ③ flowId 不一致防护：聚合已回填其他实例号 → 拒绝（正常路径：直连回调时此处回填）
        if (loi.getApprovalFlowId() != null && req.getFlowId() != null
                && !loi.getApprovalFlowId().equals(req.getFlowId())) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "审批流实例号不匹配，拒绝过期回执");
        }

        // 直连回调路径（未经 outbox handler）时回填流程实例号
        if (loi.getApprovalFlowId() == null && req.getFlowId() != null && !req.getFlowId().isEmpty()) {
            loi.recordApprovalFlowId(req.getFlowId());
        }

        switch (req.getResult()) {
            case PASSED:
                loi.onApprovalPassed();
                break;
            case RETURN_INITIATOR:
                loi.onApprovalReturnedToInitiator(req.getRemark());
                break;
            case RETURN_CUSTOMER:
                loi.onApprovalReturnedToCustomer(req.getRemark());
                break;
            default:
                throw new BusinessException(ErrorCode.ILLEGAL_STATE, "未知审批回执类型");
        }
        repository.save(loi);
        operationLog.record(Operator.system().getOperatorId(), Operator.system().getOperatorName(),
                "APPROVAL_" + req.getResult().name(), applyNo, req.getRemark());
    }
}
