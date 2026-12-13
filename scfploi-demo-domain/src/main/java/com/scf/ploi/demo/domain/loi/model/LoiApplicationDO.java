package com.scf.ploi.demo.domain.loi.model;

import com.scf.ploi.demo.domain.loi.event.LoiApprovalStartedEvent;
import com.scf.ploi.demo.domain.loi.event.LoiIssuedEvent;
import com.scf.ploi.demo.domain.loi.event.MasterContractRequestedEvent;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.DomainEvent;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 保函开立申请聚合根——保函产品全流程的唯一编排事实来源。
 * <p>
 * 动作 = 状态机迁移：guard（当前状态 + 业务规则）→ 迁移 → 记领域事件；
 * 不调外部系统（风控/审批流/作业/核心都在应用服务层外呼）。
 * 状态机完整迁移表见设计文档附录 A.2。
 */
@Getter
public class LoiApplicationDO {

    // ===== 标识 =====
    private LoiApplyId id;
    private ApplyStatus status;

    // ===== 基本信息 =====
    private CustomerInfo customer;
    private Money amount;
    private DateRange period;
    private String guaranteeType;
    private Channel channel;

    // ===== 对其他聚合/上下文的引用（只存编号）=====
    private SigningElementRef signingElement;
    private MarginAccountRef marginAccount;
    private String preApplyNo;

    // ===== 详情页手工录入 =====
    private SupplementaryCreditInfo creditInfo;
    private boolean creditInfoConfirmed;

    // ===== 审批/作业轮次标识（outbox 下游幂等键）=====
    private int approvalRound;
    private String approvalFlowId;
    private String jobRequestId;
    private boolean jobSubmitted;

    // ===== 其他 =====
    private String masterContractNo;
    private String remark;
    private List<DomainEvent> events = new ArrayList<>();

    public static LoiApplicationDO submit(LoiApplyId id, CustomerInfo customer, Money amount,
                                          DateRange period, String guaranteeType, Channel channel,
                                          SigningElementRef signingElement, MarginAccountRef marginAccount,
                                          String preApplyNo) {
        LoiApplicationDO a = new LoiApplicationDO();
        a.id = id;
        a.status = ApplyStatus.SUBMITTED;
        a.customer = customer;
        a.amount = amount;
        a.period = period;
        a.guaranteeType = guaranteeType;
        a.channel = channel;
        a.signingElement = signingElement;
        a.marginAccount = marginAccount;
        a.preApplyNo = preApplyNo;
        return a;
    }

    // ===== 环节 4：受理（风控与开户入金在应用层外呼，结果传入）=====

    public void accept(Operator op, RiskCheckResult risk) {
        guard(status == ApplyStatus.SUBMITTED, "仅已提交至银行状态可受理");
        if (!risk.isPassed()) {
            throw new BusinessException(ErrorCode.RISK_FAILED,
                    "风控检查未通过：" + String.join("；", risk.getReasons()));
        }
        this.status = ApplyStatus.ACCEPTED;
    }

    // ===== 环节 4b：详情确认（ACCEPTED 内普通动作，不迁状态）=====

    public void confirmCreditInfo(Operator op, SupplementaryCreditInfo info) {
        guard(status == ApplyStatus.ACCEPTED, "仅已受理状态可确认补充信贷信息");
        // 空信息不得置确认位：否则空数据即可满足发起审批的 guard（确认位是审批前置条件）
        guard(info != null
                        && !blank(info.getCreditUse())
                        && !blank(info.getRepaymentSource()),
                "信贷用途与还款来源不能为空");
        this.creditInfo = info;
        this.creditInfoConfirmed = true;
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    // ===== 环节 5：发起审批 / 审批回执（四岗只建模三态）=====

    public void startApproval(Operator op) {
        guard(status == ApplyStatus.ACCEPTED, "仅已受理状态可发起审批");
        guard(creditInfoConfirmed, "补充信贷信息未确认，不可发起审批");
        this.approvalRound++;
        this.status = ApplyStatus.IN_APPROVAL;
        this.events.add(new LoiApprovalStartedEvent(id.getValue(), approvalRound));
    }

    /** 审批流系统创建流程后回填实例号（幂等：本轮已有实例号则拒绝重复回填）。 */
    public void recordApprovalFlowId(String flowId) {
        guard(status == ApplyStatus.IN_APPROVAL, "仅审批中状态可回填审批流实例号");
        guard(approvalFlowId == null, "本轮审批流实例号已存在");
        this.approvalFlowId = flowId;
    }

    public void onApprovalPassed() {
        guard(status == ApplyStatus.IN_APPROVAL, "仅审批中状态可接收审批通过回执");
        this.status = ApplyStatus.APPROVED;
    }

    public void onApprovalReturnedToInitiator(String remark) {
        guard(status == ApplyStatus.IN_APPROVAL, "仅审批中状态可接收退回回执");
        this.remark = truncate(remark);
        this.status = ApplyStatus.ACCEPTED;
        this.approvalFlowId = null; // 本轮流程已终止；重新发起时生成新实例号
    }

    public void onApprovalReturnedToCustomer(String remark) {
        guard(status == ApplyStatus.IN_APPROVAL, "仅审批中状态可接收退回回执");
        this.remark = truncate(remark);
        this.status = ApplyStatus.RETURNED_TO_CUSTOMER;
        this.approvalFlowId = null;
    }

    // ===== 环节 6：发送作业 / 定时回执 =====

    public void sendToWorkflow(Operator op) {
        guard(status == ApplyStatus.APPROVED, "仅已审批状态可发送作业");
        this.jobRequestId = newJobRequestId();
        this.jobSubmitted = false;
        this.status = ApplyStatus.MC_GENERATING;
        this.events.add(new MasterContractRequestedEvent(id.getValue(), jobRequestId));
    }

    public void resendToWorkflow(Operator op) {
        guard(status == ApplyStatus.MC_FAILED, "仅主合同生成失败状态可重发作业");
        this.jobRequestId = newJobRequestId();
        this.jobSubmitted = false;
        this.status = ApplyStatus.MC_GENERATING;
        this.events.add(new MasterContractRequestedEvent(id.getValue(), jobRequestId));
    }

    /** 事件处理器投递成功后回填（幂等：本轮作业已提交标记）。 */
    public void markJobSubmitted() {
        guard(status == ApplyStatus.MC_GENERATING, "仅主合同生成中状态可标记作业已提交");
        this.jobSubmitted = true;
    }

    public void onMasterContractGenerated(String contractNo) {
        guard(status == ApplyStatus.MC_GENERATING, "仅主合同生成中状态可接收生成成功回执");
        // 空合同号不得放行：否则可一路走到开立，LoiIssued 事件携带空主合同号
        guard(contractNo != null && !contractNo.trim().isEmpty(), "主合同号不能为空");
        this.masterContractNo = contractNo;
        this.status = ApplyStatus.MC_READY;
    }

    public void onMasterContractFailed(String reason) {
        guard(status == ApplyStatus.MC_GENERATING, "仅主合同生成中状态可接收生成失败回执");
        this.remark = reason;
        this.status = ApplyStatus.MC_FAILED;
    }

    // ===== 环节 7：下柜放款（核心系统调用在应用层，成功后落终态）=====

    public void bookAndIssue(Operator op) {
        guard(status == ApplyStatus.MC_READY, "仅待下柜开立状态可下柜放款");
        this.status = ApplyStatus.ISSUED;
        this.events.add(new LoiIssuedEvent(id.getValue(), masterContractNo));
    }

    // ===== 审核回滚（已审批/主合同生成失败/待下柜开立 → 已受理）=====

    public void rollbackToAccept(Operator op, String remark) {
        Set<ApplyStatus> allowed = EnumSet.of(ApplyStatus.APPROVED, ApplyStatus.MC_FAILED, ApplyStatus.MC_READY);
        guard(allowed.contains(status), "仅已审批/主合同生成失败/待下柜开立状态可审核回滚");
        this.remark = truncate(remark);
        this.status = ApplyStatus.ACCEPTED;
        // 本轮流程/作业全部作废：主合同号不清理会残留到详情页；
        // jobRequestId/jobSubmitted 不清理会被迟到的旧事件重放误判为"本轮已提交"。
        this.approvalFlowId = null;
        this.jobRequestId = null;
        this.jobSubmitted = false;
        this.masterContractNo = null;
    }

    // ===== 事件收集 =====

    /** 仓储回灌（恢复路径，不破坏状态封装的唯一入口）。 */
    public static LoiApplicationDO rehydrate(String id, String status, String customerNo, String customerName,
                                             String amount, String currency, java.time.LocalDate start,
                                             java.time.LocalDate end, String guaranteeType, String channel,
                                             String signingElementNo, String marginAccountNo, String preApplyNo,
                                             String masterContractNo, int approvalRound, String approvalFlowId,
                                             String jobRequestId, boolean jobSubmitted, String remark,
                                             String creditUse, String repaymentSource, String creditRemark,
                                             boolean creditInfoConfirmed) {
        LoiApplicationDO a = new LoiApplicationDO();
        a.id = LoiApplyId.of(id);
        a.status = ApplyStatus.valueOf(status);
        a.customer = new CustomerInfo(customerNo, customerName);
        a.amount = Money.of(amount, currency);
        a.period = DateRange.of(start, end);
        a.guaranteeType = guaranteeType;
        a.channel = Channel.valueOf(channel);
        a.signingElement = signingElementNo == null ? null : new SigningElementRef(signingElementNo);
        a.marginAccount = marginAccountNo == null ? null : new MarginAccountRef(marginAccountNo);
        a.preApplyNo = preApplyNo;
        a.masterContractNo = masterContractNo;
        a.approvalRound = approvalRound;
        a.approvalFlowId = approvalFlowId;
        a.jobRequestId = jobRequestId;
        a.jobSubmitted = jobSubmitted;
        a.remark = remark;
        a.creditInfo = new SupplementaryCreditInfo(creditUse, repaymentSource, creditRemark);
        a.creditInfoConfirmed = creditInfoConfirmed;
        return a;
    }

    public List<DomainEvent> popEvents() {
        List<DomainEvent> snapshot = new ArrayList<>(events);
        events.clear();
        return snapshot;
    }

    // ===== 可用动作（actions 查询唯一事实来源，前端按钮据此渲染）=====

    public static List<ApplyAction> allowedActions(ApplyStatus status) {
        switch (status) {
            case SUBMITTED:
                return Collections.singletonList(ApplyAction.ACCEPT);
            case ACCEPTED:
                return Arrays.asList(ApplyAction.CONFIRM_CREDIT_INFO, ApplyAction.START_APPROVAL);
            case APPROVED:
                return Arrays.asList(ApplyAction.SEND_TO_WORKFLOW, ApplyAction.ROLLBACK);
            case MC_READY:
                return Arrays.asList(ApplyAction.BOOK_AND_ISSUE, ApplyAction.ROLLBACK);
            case MC_FAILED:
                return Arrays.asList(ApplyAction.RESEND_TO_WORKFLOW, ApplyAction.ROLLBACK);
            default:
                return Collections.emptyList();
        }
    }

    private String newJobRequestId() {
        return id.getValue() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private void guard(boolean ok, String message) {
        if (!ok) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, message);
        }
    }

    /** remark 列 VARCHAR(500)：超长在聚合入口截断，避免裸持久化异常。 */
    private String truncate(String s) {
        return (s == null || s.length() <= 500) ? s : s.substring(0, 500);
    }
}
