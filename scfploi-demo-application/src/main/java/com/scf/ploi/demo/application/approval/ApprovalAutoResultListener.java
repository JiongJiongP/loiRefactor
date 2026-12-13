package com.scf.ploi.demo.application.approval;

import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO;
import com.scf.ploi.demo.application.loi.HandleApprovalCallbackService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * mock 审批流自动完成事件的桥接：转为正式回执，走 HandleApprovalCallback 用例。
 * 生产上审批流系统直接回调 REST 接口（Task 13 的 approval-result 端点）。
 */
@Component
public class ApprovalAutoResultListener {

    private final HandleApprovalCallbackService callbackService;

    public ApprovalAutoResultListener(HandleApprovalCallbackService callbackService) {
        this.callbackService = callbackService;
    }

    @EventListener
    public void on(ApprovalAutoResultEvent event) {
        ApprovalCallbackRequestDTO req = new ApprovalCallbackRequestDTO();
        req.setResult(event.getResult());
        req.setFlowId(event.getFlowId());
        req.setApprovalRound(event.getApprovalRound());
        req.setRemark(event.getRemark());
        callbackService.handle(event.getApplyNo(), req);
    }
}
