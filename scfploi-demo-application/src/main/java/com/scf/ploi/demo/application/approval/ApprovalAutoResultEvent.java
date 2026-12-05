package com.scf.ploi.demo.application.approval;

import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO.ApprovalResult;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * mock 审批流自动完成后的 Spring 事件（应用内通知，非领域事件）。
 * 由 MockApprovalSystem 发布，ApprovalAutoResultListener 转用例回执处理。
 */
@Getter
@RequiredArgsConstructor
public class ApprovalAutoResultEvent {

    private final String applyNo;
    private final String flowId;
    private final ApprovalResult result;
    private final String remark;
}
