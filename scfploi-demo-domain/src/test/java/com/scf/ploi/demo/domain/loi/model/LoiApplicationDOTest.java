package com.scf.ploi.demo.domain.loi.model;

import com.scf.ploi.demo.domain.loi.event.LoiApprovalStartedEvent;
import com.scf.ploi.demo.domain.loi.event.LoiIssuedEvent;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.DomainEvent;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoiApplicationDOTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");
    private static final DateRange PERIOD = DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1));

    private LoiApplicationDO submitted() {
        return LoiApplicationDO.submit(LoiApplyId.of("LOI1"),
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                PERIOD, "履约保函", Channel.EBANK,
                new SigningElementRef("SE001"), new MarginAccountRef("MA001"), "PRE1");
    }

    private LoiApplicationDO accepted() {
        LoiApplicationDO a = submitted();
        a.accept(OP, RiskCheckResult.pass());
        return a;
    }

    private LoiApplicationDO approved() {
        LoiApplicationDO a = accepted();
        a.confirmCreditInfo(OP, new SupplementaryCreditInfo("流动资金", "应收账款回款", "无"));
        a.startApproval(OP);
        a.recordApprovalFlowId("F1");
        a.onApprovalPassed();
        return a;
    }

    private LoiApplicationDO mcGenerating() {
        LoiApplicationDO a = approved();
        a.sendToWorkflow(OP);
        return a;
    }

    @Test
    void submit_createsSubmitted() {
        LoiApplicationDO a = submitted();
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.SUBMITTED);
        assertThat(a.getApprovalRound()).isZero();
        assertThat(a.isCreditInfoConfirmed()).isFalse();
    }

    @Test
    void accept_requiresSubmittedAndRiskPassed() {
        LoiApplicationDO a = submitted();
        assertThatThrownBy(() -> a.accept(OP, RiskCheckResult.fail("命中黑名单")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("RISK_FAILED");
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.SUBMITTED);

        a.accept(OP, RiskCheckResult.pass());
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.ACCEPTED);
    }

    @Test
    void startApproval_requiresCreditInfoConfirmed() {
        LoiApplicationDO a = accepted();
        assertThatThrownBy(() -> a.startApproval(OP))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
    }

    @Test
    void returnedToInitiator_thenRestart_incrementsRoundAndClearsFlowId() {
        LoiApplicationDO a = accepted();
        a.confirmCreditInfo(OP, new SupplementaryCreditInfo("流动资金", "应收账款回款", "无"));
        a.startApproval(OP);
        assertThat(a.getApprovalRound()).isEqualTo(1);
        a.recordApprovalFlowId("F1");
        a.popEvents(); // 用例在每轮动作后即排空事件（模拟真实链路）
        a.onApprovalReturnedToInitiator("补充担保材料");
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.ACCEPTED);
        assertThat(a.getApprovalFlowId()).isNull();

        a.startApproval(OP);
        assertThat(a.getApprovalRound()).isEqualTo(2);
        List<DomainEvent> events = a.popEvents();
        assertThat(events).hasSize(1);
        LoiApprovalStartedEvent e = (LoiApprovalStartedEvent) events.get(0);
        assertThat(e.getApprovalRound()).isEqualTo(2);
        assertThat(e.getApplyNo()).isEqualTo("LOI1");
    }

    @Test
    void sendToWorkflow_generatesJobRequestId() {
        LoiApplicationDO a = mcGenerating();
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.MC_GENERATING);
        assertThat(a.getJobRequestId()).startsWith("LOI1-");
    }

    @Test
    void resend_regeneratesJobRequestId() {
        LoiApplicationDO a = mcGenerating();
        String first = a.getJobRequestId();
        a.onMasterContractFailed("作业生成失败");
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.MC_FAILED);
        a.resendToWorkflow(OP);
        assertThat(a.getJobRequestId()).isNotEqualTo(first);
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.MC_GENERATING);
    }

    @Test
    void rollback_allowedFromApprovedMcFailedMcReady() {
        LoiApplicationDO fromApproved = approved();
        fromApproved.rollbackToAccept(OP, "信贷要素有误");
        assertThat(fromApproved.getStatus()).isEqualTo(ApplyStatus.ACCEPTED);

        LoiApplicationDO fromMcFailed = mcGenerating();
        fromMcFailed.onMasterContractFailed("失败");
        fromMcFailed.rollbackToAccept(OP, "重新走审批");
        assertThat(fromMcFailed.getStatus()).isEqualTo(ApplyStatus.ACCEPTED);

        LoiApplicationDO fromMcReady = mcGenerating();
        fromMcReady.onMasterContractGenerated("MC-1");
        fromMcReady.rollbackToAccept(OP, "下柜失败后回滚");
        assertThat(fromMcReady.getStatus()).isEqualTo(ApplyStatus.ACCEPTED);

        assertThatThrownBy(() -> submitted().rollbackToAccept(OP, "x"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
    }

    @Test
    void rollback_clearsFlowAndJobAndContractFields() {
        LoiApplicationDO a = mcGenerating();
        a.markJobSubmitted();
        a.onMasterContractGenerated("MC-1");
        assertThat(a.getMasterContractNo()).isEqualTo("MC-1");
        assertThat(a.getJobRequestId()).isNotNull();

        a.rollbackToAccept(OP, "回滚");

        // 旧轮流程/作业痕迹必须全部清理：否则详情页残留旧合同号、
        // 迟到的旧作业事件也可能被误判为"本轮已提交"
        assertThat(a.getApprovalFlowId()).isNull();
        assertThat(a.getJobRequestId()).isNull();
        assertThat(a.isJobSubmitted()).isFalse();
        assertThat(a.getMasterContractNo()).isNull();
    }

    @Test
    void onMasterContractGenerated_rejectsBlankContractNo() {
        LoiApplicationDO a = mcGenerating();
        assertThatThrownBy(() -> a.onMasterContractGenerated(null))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThatThrownBy(() -> a.onMasterContractGenerated("  "))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.MC_GENERATING);
    }

    @Test
    void confirmCreditInfo_rejectsBlankRequiredFields() {
        LoiApplicationDO a = accepted();
        assertThatThrownBy(() -> a.confirmCreditInfo(OP, new SupplementaryCreditInfo("", "还款来源", "无")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThatThrownBy(() -> a.confirmCreditInfo(OP, new SupplementaryCreditInfo(null, "还款来源", "无")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThatThrownBy(() -> a.confirmCreditInfo(OP, null))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThat(a.isCreditInfoConfirmed()).isFalse();
    }

    @Test
    void bookAndIssue_addsLoiIssuedEvent() {
        LoiApplicationDO a = mcGenerating();
        a.popEvents();
        a.onMasterContractGenerated("MC-1");
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.MC_READY);
        a.bookAndIssue(OP);
        assertThat(a.getStatus()).isEqualTo(ApplyStatus.ISSUED);
        List<DomainEvent> events = a.popEvents();
        assertThat(events).hasSize(1);
        LoiIssuedEvent e = (LoiIssuedEvent) events.get(0);
        assertThat(e.getApplyNo()).isEqualTo("LOI1");
        assertThat(e.getMasterContractNo()).isEqualTo("MC-1");
    }

    @Test
    void allowedActions_matchesTransitionTable() {
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.SUBMITTED))
                .containsExactly(ApplyAction.ACCEPT);
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.ACCEPTED))
                .containsExactly(ApplyAction.CONFIRM_CREDIT_INFO, ApplyAction.START_APPROVAL);
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.IN_APPROVAL)).isEmpty();
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.APPROVED))
                .containsExactly(ApplyAction.SEND_TO_WORKFLOW, ApplyAction.ROLLBACK);
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.MC_GENERATING)).isEmpty();
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.MC_READY))
                .containsExactly(ApplyAction.BOOK_AND_ISSUE, ApplyAction.ROLLBACK);
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.MC_FAILED))
                .containsExactly(ApplyAction.RESEND_TO_WORKFLOW, ApplyAction.ROLLBACK);
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.ISSUED)).isEmpty();
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.RETURNED_TO_CUSTOMER)).isEmpty();
        assertThat(LoiApplicationDO.allowedActions(ApplyStatus.SUBMITTED))
                .isNotSameAs(Collections.emptyList());
        assertThat(Arrays.asList(ApplyStatus.values()).contains(null)).isFalse();
    }
}
