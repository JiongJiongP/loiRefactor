package com.scf.ploi.demo.api.dto;

import lombok.Data;

/**
 * 审批流系统回执（四岗审批只建模三态：通过 / 退回发起人 / 退回网银）。
 */
@Data
public class ApprovalCallbackRequestDTO {

    private ApprovalResult result;

    /** 审批流实例号 */
    private String flowId;

    /**
     * 审批轮次（回执回显发起时的轮次）。
     * 用于拒绝过期回执：退回发起人/审核回滚后重发的同一笔申请会产生多轮审批，
     * 上一轮的迟到回执若不带轮次可能驱动当前轮状态（见 HandleApprovalCallbackService）。
     */
    private Integer approvalRound;

    private String remark;

    public enum ApprovalResult {
        PASSED,
        RETURN_INITIATOR,
        RETURN_CUSTOMER
    }
}
