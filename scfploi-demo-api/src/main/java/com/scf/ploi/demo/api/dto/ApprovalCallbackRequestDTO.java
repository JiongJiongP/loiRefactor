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

    private String remark;

    public enum ApprovalResult {
        PASSED,
        RETURN_INITIATOR,
        RETURN_CUSTOMER
    }
}
