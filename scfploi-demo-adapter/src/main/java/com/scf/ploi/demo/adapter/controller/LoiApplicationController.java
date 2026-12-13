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

    /** 受理：SUBMITTED→ACCEPTED（应用层外呼风控+账户中台，guard 在聚合） */
    @PostMapping("/{id}/accept")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> accept(@PathVariable("id") String applyNo,
                                    @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                    @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        acceptService.accept(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    /** 详情确认：ACCEPTED 自环动作（保存补充信贷信息，不迁状态） */
    @PutMapping("/{id}/credit-info")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> confirmCreditInfo(@PathVariable("id") String applyNo,
                                               @RequestBody ConfirmCreditInfoRequestDTO req) {
        confirmService.confirm(applyNo, operator(req.getOperatorId(), req.getOperatorName()),
                new SupplementaryCreditInfo(req.getCreditUse(), req.getRepaymentSource(), req.getRemark()));
        return ApiResponse.success(null);
    }

    /** 发起审批：ACCEPTED→IN_APPROVAL（发 LoiApprovalStarted 事件） */
    @PostMapping("/{id}/approval")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> startApproval(@PathVariable("id") String applyNo,
                                           @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                           @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        startApprovalService.start(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    /** 审批流系统回执（无角色）：通过/退回发起人/退回网银 → 聚合三态迁移 */
    @PostMapping("/{id}/approval-result")
    public ApiResponse<Void> approvalResult(@PathVariable("id") String applyNo,
                                            @RequestBody ApprovalCallbackRequestDTO req) {
        callbackService.handle(applyNo, req);
        return ApiResponse.success(null);
    }

    /** 发送作业：APPROVED→MC_GENERATING（发 MasterContractRequested 事件） */
    @PostMapping("/{id}/master-contract")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> sendToWorkflow(@PathVariable("id") String applyNo,
                                            @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                            @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        sendService.send(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    /** 重发作业：MC_FAILED→MC_GENERATING（生成新 jobRequestId 后再次发事件） */
    @PostMapping("/{id}/master-contract/resend")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> resendToWorkflow(@PathVariable("id") String applyNo,
                                              @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                              @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        resendService.resend(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    /** 审核回滚：APPROVED/MC_FAILED/MC_READY→ACCEPTED（改补充信贷信息后重新走审批链路） */
    @PostMapping("/{id}/rollback")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> rollback(@PathVariable("id") String applyNo,
                                      @RequestBody RollbackRequestDTO req) {
        rollbackService.rollback(applyNo, operator(req.getOperatorId(), req.getOperatorName()), req.getRemark());
        return ApiResponse.success(null);
    }

    /** 下柜放款：MC_READY→ISSUED 终态（发 LoiIssued 事件通知网银） */
    @PostMapping("/{id}/book-issue")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> bookAndIssue(@PathVariable("id") String applyNo,
                                          @RequestHeader(value = OperatorHeader.X_OPERATOR_ID, required = false) String operatorId,
                                          @RequestHeader(value = OperatorHeader.X_OPERATOR_NAME, required = false) String operatorName) {
        bookService.bookAndIssue(applyNo, operator(operatorId, operatorName));
        return ApiResponse.success(null);
    }

    /** 开立管理页列表（读模型直查） */
    @GetMapping
    public ApiResponse<List<LoiListVO>> list() {
        return ApiResponse.success(queryService.list());
    }

    /** 详情页（8 区块读模型） */
    @GetMapping("/{id}/detail")
    public ApiResponse<LoiDetailVO> detail(@PathVariable("id") String applyNo) {
        return ApiResponse.success(queryService.detail(applyNo));
    }

    /** 可用动作查询：状态机迁移表驱动前端按钮渲染（设计文档 §7.4） */
    @GetMapping("/{id}/actions")
    public ApiResponse<List<ActionVO>> actions(@PathVariable("id") String applyNo) {
        return ApiResponse.success(queryService.actionsOf(applyNo));
    }

    /** 演示用操作员构造：请求头缺失时降级为系统操作员。 */
    private Operator operator(String id, String name) {
        return new Operator(id == null ? "SYSTEM" : id, name == null ? "系统" : name);
    }
}
