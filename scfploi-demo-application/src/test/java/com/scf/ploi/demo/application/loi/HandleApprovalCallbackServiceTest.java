package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO;
import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO.ApprovalResult;
import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.Channel;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.model.SigningElementRef;
import com.scf.ploi.demo.domain.loi.model.SupplementaryCreditInfo;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 审批回执用例测试：同一申请会合法产生多轮审批，重点覆盖
 * 过期回执（轮次/实例号不匹配）与重复回执（结果已应用）两类防御。
 */
class HandleApprovalCallbackServiceTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    /** 构造一笔"已受理+信贷已确认"的申请。 */
    private LoiApplicationDO accepted() {
        LoiApplicationDO a = LoiApplicationDO.submit(LoiApplyId.of("LOI1"),
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Channel.EBANK,
                new SigningElementRef("SE001"), new MarginAccountRef("MA001"), "PRE1");
        a.accept(OP, RiskCheckResult.pass());
        a.confirmCreditInfo(OP, new SupplementaryCreditInfo("流动资金", "应收账款回款", "无"));
        return a;
    }

    /** 发起第 round 轮审批（IN_APPROVAL，未回填实例号）。 */
    private LoiApplicationDO inApproval(int round) {
        LoiApplicationDO a = accepted();
        a.startApproval(OP);
        a.popEvents();
        for (int i = 1; i < round; i++) {
            a.onApprovalReturnedToInitiator("退回");
            a.startApproval(OP);
            a.popEvents();
        }
        return a;
    }

    private ApprovalCallbackRequestDTO callback(ApprovalResult result, String flowId, Integer round) {
        ApprovalCallbackRequestDTO req = new ApprovalCallbackRequestDTO();
        req.setResult(result);
        req.setFlowId(flowId);
        req.setApprovalRound(round);
        return req;
    }

    private HandleApprovalCallbackService svc(LoiApplicationRepository repo) {
        return new HandleApprovalCallbackService(repo, mock(OperationLogPort.class));
    }

    @Test
    void staleRoundCallback_isRejected() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO loi = inApproval(2); // 当前第 2 轮
        when(repo.findById(LoiApplyId.of("LOI1"))).thenReturn(Optional.of(loi));

        // 第 1 轮的迟到/重试回执不得驱动第 2 轮状态
        assertThatThrownBy(() -> svc(repo).handle("LOI1",
                callback(ApprovalResult.PASSED, "APR-LOI1-1", 1)))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThat(loi.getStatus()).isEqualTo(ApplyStatus.IN_APPROVAL);
        verify(repo, never()).save(any(LoiApplicationDO.class));
    }

    @Test
    void duplicateCallback_afterApplied_isIdempotentSuccess() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO loi = inApproval(1);
        loi.recordApprovalFlowId("APR-LOI1-1");
        loi.onApprovalPassed(); // 结果已应用：APPROVED
        when(repo.findById(LoiApplyId.of("LOI1"))).thenReturn(Optional.of(loi));

        // 回调重试：不报错（避免重试风暴）、不重复落库
        svc(repo).handle("LOI1", callback(ApprovalResult.PASSED, "APR-LOI1-1", 1));

        assertThat(loi.getStatus()).isEqualTo(ApplyStatus.APPROVED);
        verify(repo, never()).save(any(LoiApplicationDO.class));
    }

    @Test
    void mismatchedFlowId_isRejected() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO loi = inApproval(1);
        loi.recordApprovalFlowId("APR-LOI1-1");
        when(repo.findById(LoiApplyId.of("LOI1"))).thenReturn(Optional.of(loi));

        assertThatThrownBy(() -> svc(repo).handle("LOI1",
                callback(ApprovalResult.PASSED, "APR-LOI1-99", 1)))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
        assertThat(loi.getStatus()).isEqualTo(ApplyStatus.IN_APPROVAL);
    }

    @Test
    void normalCallback_appliesAndBackfillsFlowId() {
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO loi = inApproval(1);
        when(repo.findById(LoiApplyId.of("LOI1"))).thenReturn(Optional.of(loi));

        svc(repo).handle("LOI1", callback(ApprovalResult.PASSED, "APR-LOI1-1", 1));

        assertThat(loi.getStatus()).isEqualTo(ApplyStatus.APPROVED);
        assertThat(loi.getApprovalFlowId()).isEqualTo("APR-LOI1-1");
        verify(repo).save(loi);
    }
}
