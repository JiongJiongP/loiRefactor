package com.scf.ploi.demo.adapter.controller;

import com.scf.ploi.demo.api.common.ApiResponse;
import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO;
import com.scf.ploi.demo.api.dto.ConfirmCreditInfoRequestDTO;
import com.scf.ploi.demo.api.dto.OperatorHeader;
import com.scf.ploi.demo.api.dto.RollbackRequestDTO;
import com.scf.ploi.demo.api.dto.SubmitLoiApplicationRequestDTO;
import com.scf.ploi.demo.api.role.RequireRole;
import com.scf.ploi.demo.api.role.Role;
import com.scf.ploi.demo.application.loi.AcceptLoiApplicationService;
import com.scf.ploi.demo.application.loi.BookAndIssueService;
import com.scf.ploi.demo.application.loi.ConfirmCreditInfoService;
import com.scf.ploi.demo.application.loi.HandleApprovalCallbackService;
import com.scf.ploi.demo.application.loi.ResendToWorkflowService;
import com.scf.ploi.demo.application.loi.RollbackToAcceptService;
import com.scf.ploi.demo.application.loi.SendToWorkflowService;
import com.scf.ploi.demo.application.loi.StartApprovalService;
import com.scf.ploi.demo.application.loi.SubmitLoiApplicationService;
import com.scf.ploi.demo.application.query.LoiQueryService;
import com.scf.ploi.demo.application.query.vo.ActionVO;
import com.scf.ploi.demo.application.query.vo.LoiDetailVO;
import com.scf.ploi.demo.application.query.vo.LoiListVO;
import com.scf.ploi.demo.domain.loi.model.SupplementaryCreditInfo;
import com.scf.ploi.demo.domain.shared.Operator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 开立申请入口（spec §7.1 接口地图的 REST 全集）。
 * 资源 + 动词子路径：扫一遍本类即知保函开立全流程能力；可用动作由状态机 actions 接口驱动。
 */
@RestController
@RequestMapping("/loi-applications")
public class LoiApplicationController {

    private final SubmitLoiApplicationService submitService;
    private final AcceptLoiApplicationService acceptService;
    private final ConfirmCreditInfoService confirmService;
    private final StartApprovalService startApprovalService;
    private final HandleApprovalCallbackService callbackService;
    private final SendToWorkflowService sendService;
    private final ResendToWorkflowService resendService;
    private final RollbackToAcceptService rollbackService;
    private final BookAndIssueService bookService;
    private final LoiQueryService queryService;

    public LoiApplicationController(SubmitLoiApplicationService submitService,
                                    AcceptLoiApplicationService acceptService,
                                    ConfirmCreditInfoService confirmService,
                                    StartApprovalService startApprovalService,
                                    HandleApprovalCallbackService callbackService,
                                    SendToWorkflowService sendService,
                                    ResendToWorkflowService resendService,
                                    RollbackToAcceptService rollbackService,
                                    BookAndIssueService bookService,
                                    LoiQueryService queryService) {
        this.submitService = submitService;
        this.acceptService = acceptService;
        this.confirmService = confirmService;
        this.startApprovalService = startApprovalService;
        this.callbackService = callbackService;
        this.sendService = sendService;
        this.resendService = resendService;
        this.rollbackService = rollbackService;
        this.bookService = bookService;
        this.queryService = queryService;
    }

    /** 网银回调 / 直连渠道（无角色，系统间） */
    @PostMapping
    public ApiResponse<String> submit(@RequestBody SubmitLoiApplicationRequestDTO req) {
        return ApiResponse.success(submitService.submit(req).getValue());
    }

    @PostMapping("/{id}/accept")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> accept(@PathVariable("id") String applyNo,
                                    @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                    @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        acceptService.accept(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    @PutMapping("/{id}/credit-info")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> confirmCreditInfo(@PathVariable("id") String applyNo,
                                               @RequestBody ConfirmCreditInfoRequestDTO req) {
        confirmService.confirm(applyNo, operator(req.getOperatorId(), req.getOperatorName()),
                new SupplementaryCreditInfo(req.getCreditUse(), req.getRepaymentSource(), req.getRemark()));
        return ApiResponse.success(null);
    }

    @PostMapping("/{id}/approval")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> startApproval(@PathVariable("id") String applyNo,
                                           @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                           @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        startApprovalService.start(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    /** 审批流系统回执（无角色） */
    @PostMapping("/{id}/approval-result")
    public ApiResponse<Void> approvalResult(@PathVariable("id") String applyNo,
                                            @RequestBody ApprovalCallbackRequestDTO req) {
        callbackService.handle(applyNo, req);
        return ApiResponse.success(null);
    }

    @PostMapping("/{id}/master-contract")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> sendToWorkflow(@PathVariable("id") String applyNo,
                                            @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                            @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        sendService.send(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    @PostMapping("/{id}/master-contract/resend")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> resendToWorkflow(@PathVariable("id") String applyNo,
                                              @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                              @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        resendService.resend(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    @PostMapping("/{id}/rollback")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> rollback(@PathVariable("id") String applyNo,
                                      @RequestBody RollbackRequestDTO req) {
        rollbackService.rollback(applyNo, operator(req.getOperatorId(), req.getOperatorName()), req.getRemark());
        return ApiResponse.success(null);
    }

    @PostMapping("/{id}/book-issue")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> bookAndIssue(@PathVariable("id") String applyNo,
                                          @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                          @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        bookService.bookAndIssue(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    @GetMapping
    public ApiResponse<List<LoiListVO>> list() {
        return ApiResponse.success(queryService.list());
    }

    @GetMapping("/{id}/detail")
    public ApiResponse<LoiDetailVO> detail(@PathVariable("id") String applyNo) {
        return ApiResponse.success(queryService.detail(applyNo));
    }

    @GetMapping("/{id}/actions")
    public ApiResponse<List<ActionVO>> actions(@PathVariable("id") String applyNo) {
        return ApiResponse.success(queryService.actionsOf(applyNo));
    }

    private Operator operator(String id, String name) {
        return new Operator(id == null ? "SYSTEM" : id, name == null ? "系统" : name);
    }
}
