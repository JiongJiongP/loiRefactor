package com.scf.ploi.demo.boot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scf.ploi.demo.adapter.assembler.L601PreApplyAssembler;
import com.scf.ploi.demo.api.dto.SubmitLoiApplicationRequestDTO;
import com.scf.ploi.demo.api.vo.L601PreApplyVO;
import com.scf.ploi.demo.application.preapply.PreApplyResultDTO;
import com.scf.ploi.demo.application.preapply.StandardPreApplyPipeline;
import com.scf.ploi.demo.application.loi.AcceptLoiApplicationService;
import com.scf.ploi.demo.application.loi.BookAndIssueService;
import com.scf.ploi.demo.application.loi.CheckMasterContractService;
import com.scf.ploi.demo.application.loi.ConfirmCreditInfoService;
import com.scf.ploi.demo.application.loi.ResendToWorkflowService;
import com.scf.ploi.demo.application.loi.RollbackToAcceptService;
import com.scf.ploi.demo.application.loi.SendToWorkflowService;
import com.scf.ploi.demo.application.loi.StartApprovalService;
import com.scf.ploi.demo.application.loi.SubmitLoiApplicationService;
import com.scf.ploi.demo.application.preapply.ReviewPreApplicationService;
import com.scf.ploi.demo.application.query.LoiQueryService;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.SupplementaryCreditInfo;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplyStatus;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.Operator;
import com.scf.ploi.demo.infrastructure.event.OutboxDispatcher;
import com.scf.ploi.demo.infrastructure.mock.EbankNotifyStore;
import com.scf.ploi.demo.infrastructure.mock.MockApprovalSystem;
import com.scf.ploi.demo.infrastructure.mock.MockJobSystem;
import com.scf.ploi.demo.infrastructure.mock.MockRiskSystem;
import com.scf.ploi.general.application.SigningElementAppService;
import com.scf.ploi.general.domain.model.SigningElementDO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 端到端集成测试：真实 Spring 上下文 + 全部用例串联，覆盖主链路与关键分支。
 * 命名为 *Test 以保证 Surefire 默认规则纳入 mvn test（*IT 会被静默跳过，AGENTS.md 承诺落空）。
 * mock 审批流以 50ms 异步自动完成（同步完成会与 handler 回填 flowId 重入冲突，见台账 Task 15 裁决），
 * 断言用 awaitStatus 轮询；作业 mock 同步完成；outbox 手动 dispatchOnce；
 * 定时任务间隔钉大（认领机制已防并发重复投递，此为双保险）。
 */
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "demo.approval.delay-ms=50",
        "demo.job.delay-ms=0",
        "demo.approval.auto-return=pass",
        "demo.job.result=success",
        "demo.job.check-interval-ms=600000",
        "demo.outbox.dispatch-interval-ms=600000"
})
class LoiFullFlowTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    @Autowired
    private SigningElementAppService signingService;
    /** 直接调用预申请管道以验证领域异常。 */
    @Autowired
    private StandardPreApplyPipeline pipeline;
    @Autowired
    private L601PreApplyAssembler assembler;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ReviewPreApplicationService reviewService;
    @Autowired
    private SubmitLoiApplicationService submitService;
    @Autowired
    private AcceptLoiApplicationService acceptService;
    @Autowired
    private ConfirmCreditInfoService confirmService;
    @Autowired
    private StartApprovalService startService;
    @Autowired
    private SendToWorkflowService sendService;
    @Autowired
    private ResendToWorkflowService resendService;
    @Autowired
    private RollbackToAcceptService rollbackService;
    @Autowired
    private BookAndIssueService bookService;
    @Autowired
    private CheckMasterContractService checkService;
    @Autowired
    private LoiQueryService queryService;
    @Autowired
    private LoiApplicationRepository loiRepository;
    @Autowired
    private PreApplicationRepository preRepository;
    @Autowired
    private EbankNotifyStore ebankNotifyStore;
    @Autowired
    private OutboxDispatcher outboxDispatcher;
    @Autowired
    private MockRiskSystem mockRiskSystem;
    @Autowired
    private MockApprovalSystem mockApprovalSystem;
    @Autowired
    private MockJobSystem mockJobSystem;

    @AfterEach
    void resetMocks() {
        mockRiskSystem.setPass(true);
        mockApprovalSystem.setAutoReturn("pass");
        mockJobSystem.setResult("success");
    }

    private void createSigningElement(String no) {
        signingService.create(SigningElementDO.create(no, "C001", "客户A",
                "ORG1", "SUB1", new BigDecimal("500000"), "CT001"));
    }

    /** 构造所有渠道共用的标准请求，具体场景可改写金额及渠道扩展字段。 */
    private L601PreApplyVO preApplyRequest(String channelCode, String applicationId, String signingElementNo) {
        L601PreApplyVO req = new L601PreApplyVO();
        req.setChannelCode(channelCode);
        req.setApplicationId(applicationId);
        req.setApplicationTime(OffsetDateTime.parse("2026-12-01T09:30:00+08:00"));
        req.setCustomerNo("C001");
        req.setCustomerName("客户A");
        req.setAmount(new BigDecimal("100000"));
        req.setCurrency("CNY");
        req.setStartDate(LocalDate.of(2026, 12, 1));
        req.setEndDate(LocalDate.of(2027, 12, 1));
        req.setGuaranteeType("履约保函");
        req.setSigningElementNo(signingElementNo);
        return req;
    }

    /** 使用与 Controller 相同的组装器生成命令，直接调用管道以断言领域错误。 */
    private PreApplyResultDTO pushPreApply(String channelCode, String channelBizNo, String signingElementNo) {
        L601PreApplyVO request = preApplyRequest(channelCode, channelBizNo, signingElementNo);
        return pipeline.execute(assembler.toCommand(request));
    }

    /** 从真正的 HTTP 入口验证，两个渠道提交相同字段，金额按各自单位入库。 */
    @Test
    void l601_sameContractPreservesTimeAndAttachment() throws Exception {
        L601PreApplyVO request = preApplyRequest("CHANNEL_A", "IT-L601-SHARED", "SE-L601");
        L601PreApplyVO.AttachmentVO file = new L601PreApplyVO.AttachmentVO();
        file.setFileId("file|123");
        file.setDownloadVerificationCode("demo,verification|123");
        request.setAttachments(Collections.singletonList(file));

        postPreApply(request).andExpect(jsonPath("$.code").value("SUCCESS"));
        request.setChannelCode("CHANNEL_B");
        postPreApply(request).andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.downloadVerificationCode").doesNotExist());

        PreApplicationDO a = preRepository.findByChannelBizNo("CHANNEL_A", request.getApplicationId())
                .orElseThrow(AssertionError::new);
        PreApplicationDO b = preRepository.findByChannelBizNo("CHANNEL_B", request.getApplicationId())
                .orElseThrow(AssertionError::new);
        assertThat(a.getAmount().getAmount()).isEqualByComparingTo("100000");
        assertThat(b.getAmount().getAmount()).isEqualByComparingTo("1000");
        assertThat(b.getApplicationTime().toInstant()).isEqualTo(request.getApplicationTime().toInstant());
        assertThat(b.getAttachments()).singleElement().satisfies(attachment -> {
            assertThat(attachment.getFileId()).isEqualTo(file.getFileId());
            assertThat(attachment.getDownloadVerificationCode()).isEqualTo(file.getDownloadVerificationCode());
        });
    }

    /** 渠道 C 的增量字段由对应处理器校验，缺失时不会创建预申请。 */
    @Test
    void l601_channelCUsesExtensions() throws Exception {
        L601PreApplyVO request = preApplyRequest("CHANNEL_C", "IT-L601-EXT", "SE-L601");

        postPreApply(request).andExpect(jsonPath("$.code").value("BUSINESS_ERROR"))
                .andExpect(jsonPath("$.message").value(startsWith("TRADE_MODE_REQUIRED")));
        assertThat(preRepository.findByChannelBizNo("CHANNEL_C", request.getApplicationId())).isEmpty();

        request.setExtensions(Collections.singletonMap("tradeMode", "进口信用证"));
        postPreApply(request).andExpect(jsonPath("$.code").value("SUCCESS"));
    }

    /** 附件和申请时间使用统一必填规则，缺失时均不会创建申请。 */
    @Test
    void l601_rejectsIncompleteAttachmentAndMissingTime() throws Exception {
        L601PreApplyVO request = preApplyRequest("CHANNEL_A", "IT-L601-INVALID", "SE-L601");
        L601PreApplyVO.AttachmentVO file = new L601PreApplyVO.AttachmentVO();
        file.setFileId("file-123");
        request.setAttachments(Collections.singletonList(file));

        postPreApply(request).andExpect(jsonPath("$.message").value(startsWith("INVALID_PARAM")));
        request.setAttachments(Collections.emptyList());
        request.setApplicationTime(null);
        postPreApply(request).andExpect(jsonPath("$.message").value(startsWith("INVALID_PARAM")));
        assertThat(preRepository.findByChannelBizNo("CHANNEL_A", request.getApplicationId())).isEmpty();
    }

    /** 客户查询仅作日志占位，使用演示脚本之外的客户号也能提交并保留原客户号。 */
    @Test
    void l601_acceptsCustomerWithoutDemoRegistration() throws Exception {
        L601PreApplyVO request = preApplyRequest("CHANNEL_A", "IT-L601-CUSTOMER", "SE-L601");
        request.setCustomerNo("C999");

        postPreApply(request).andExpect(jsonPath("$.code").value("SUCCESS"));
        PreApplicationDO saved = preRepository.findByChannelBizNo("CHANNEL_A", request.getApplicationId())
                .orElseThrow(AssertionError::new);
        assertThat(saved.getCustomer().getCustomerNo()).isEqualTo("C999");
    }

    /** 按正式 JSON 契约调用 L601，保留响应断言给各个场景。 */
    private ResultActions postPreApply(L601PreApplyVO request) throws Exception {
        return mockMvc.perform(post("/loi/pre-apply").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isOk());
    }

    private String submit(String preApplyNo, String suffix, String signingElementNo) {
        SubmitLoiApplicationRequestDTO req = new SubmitLoiApplicationRequestDTO();
        req.setCustomerNo("C001");
        req.setCustomerName("客户A");
        req.setAmount("100000");
        req.setCurrency("CNY");
        req.setStartDate("2026-12-01");
        req.setEndDate("2027-12-01");
        req.setGuaranteeType("履约保函");
        req.setChannel("EBANK");
        req.setSigningElementNo(signingElementNo);
        req.setMarginAccountNo("MA-IT-" + suffix);
        req.setPreApplyNo(preApplyNo);
        return submitService.submit(req).getValue();
    }

    /** 建一笔走到"已受理+信贷已确认"的申请。 */
    private String applicationReadyForApproval(String suffix) {
        String se = "SE-IT" + suffix;
        createSigningElement(se);
        PreApplyResultDTO pre = pushPreApply("CHANNEL_A", "IT-BIZ-" + suffix, se);
        reviewService.review(pre.getPreApplyNo(), OP, true, null);
        String applyNo = submit(pre.getPreApplyNo(), suffix, se);
        acceptService.accept(applyNo, OP);
        confirmService.confirm(applyNo, OP,
                new SupplementaryCreditInfo("流动资金", "应收账款回款", "无"));
        return applyNo;
    }

    /** 走审批：发起 → outbox 投递 → 等 mock 自动回执。 */
    private void startAndAwaitApproval(String applyNo) throws InterruptedException {
        startService.start(applyNo, OP);
        outboxDispatcher.dispatchOnce();
        awaitStatus(applyNo, ApplyStatus.APPROVED);
    }

    private ApplyStatus statusOf(String applyNo) {
        return loiRepository.findById(LoiApplyId.of(applyNo)).map(LoiApplicationDO::getStatus)
                .orElseThrow(AssertionError::new);
    }

    private void awaitStatus(String applyNo, ApplyStatus expected) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            if (statusOf(applyNo) == expected) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("等待状态超时，当前：" + statusOf(applyNo) + "，期望：" + expected);
    }

    @Test
    void mainFlow_preApplyToIssued() throws Exception {
        createSigningElement("SE-IT1");
        PreApplyResultDTO pre = pushPreApply("CHANNEL_A", "IT-BIZ-1", "SE-IT1");
        reviewService.review(pre.getPreApplyNo(), OP, true, null);

        String applyNo = submit(pre.getPreApplyNo(), "1", "SE-IT1");
        assertThat(preRepository.findById(PreApplyId.of(pre.getPreApplyNo()))
                .map(PreApplicationDO::getStatus)).contains(PreApplyStatus.USED);
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.SUBMITTED);

        acceptService.accept(applyNo, OP);
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.ACCEPTED);

        confirmService.confirm(applyNo, OP,
                new SupplementaryCreditInfo("流动资金", "应收账款回款", "无"));
        startAndAwaitApproval(applyNo);

        sendService.send(applyNo, OP);
        outboxDispatcher.dispatchOnce(); // 投递 MasterContractRequested → 作业 mock 同步成功
        checkService.checkAll();
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.MC_READY);
        assertThat(loiRepository.findById(LoiApplyId.of(applyNo)).get().getMasterContractNo())
                .startsWith("MC-");

        bookService.bookAndIssue(applyNo, OP);
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.ISSUED);
        outboxDispatcher.dispatchOnce(); // 投递 LoiIssued → 通知网银
        assertThat(ebankNotifyStore.contains(applyNo)).isTrue();

        assertThat(queryService.detail(applyNo).getBasic().getStatus()).isEqualTo("ISSUED");
        assertThat(queryService.actionsOf(applyNo)).isEmpty(); // 终态无可用动作
    }

    @Test
    void repushConfirmed_throws() {
        createSigningElement("SE-IT2");
        PreApplyResultDTO pre = pushPreApply("CHANNEL_A", "IT-BIZ-2", "SE-IT2");
        reviewService.review(pre.getPreApplyNo(), OP, true, null);

        assertThatThrownBy(() -> pushPreApply("CHANNEL_A", "IT-BIZ-2", "SE-IT2"))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
    }

    @Test
    void riskFail_thenRetrySucceeds() {
        createSigningElement("SE-IT3");
        PreApplyResultDTO pre = pushPreApply("CHANNEL_A", "IT-BIZ-3", "SE-IT3");
        reviewService.review(pre.getPreApplyNo(), OP, true, null);
        String applyNo = submit(pre.getPreApplyNo(), "3", "SE-IT3");

        mockRiskSystem.setPass(false);
        assertThatThrownBy(() -> acceptService.accept(applyNo, OP))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("RISK_FAILED");
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.SUBMITTED);

        mockRiskSystem.setPass(true);
        acceptService.accept(applyNo, OP);
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.ACCEPTED);
    }

    @Test
    void approvalReturnedToInitiator_thenRestartRound2() throws Exception {
        String applyNo = applicationReadyForApproval("4");

        mockApprovalSystem.setAutoReturn("toInitiator");
        startService.start(applyNo, OP);
        outboxDispatcher.dispatchOnce();
        awaitStatus(applyNo, ApplyStatus.ACCEPTED);
        assertThat(loiRepository.findById(LoiApplyId.of(applyNo)).get().getApprovalRound()).isEqualTo(1);

        mockApprovalSystem.setAutoReturn("pass");
        startAndAwaitApproval(applyNo);
        assertThat(loiRepository.findById(LoiApplyId.of(applyNo)).get().getApprovalRound()).isEqualTo(2);
    }

    @Test
    void jobFail_thenResendSucceeds() throws Exception {
        String applyNo = applicationReadyForApproval("5");
        startAndAwaitApproval(applyNo);

        mockJobSystem.setResult("fail");
        sendService.send(applyNo, OP);
        outboxDispatcher.dispatchOnce();
        checkService.checkAll();
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.MC_FAILED);

        mockJobSystem.setResult("success");
        resendService.resend(applyNo, OP);
        outboxDispatcher.dispatchOnce();
        checkService.checkAll();
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.MC_READY);
    }

    @Test
    void rollbackFromMcReady_backToAccepted() throws Exception {
        String applyNo = applicationReadyForApproval("6");
        startAndAwaitApproval(applyNo);
        sendService.send(applyNo, OP);
        outboxDispatcher.dispatchOnce();
        checkService.checkAll();
        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.MC_READY);

        rollbackService.rollback(applyNo, OP, "下柜前发现要素有误");

        assertThat(statusOf(applyNo)).isEqualTo(ApplyStatus.ACCEPTED);
    }

    @Test
    void approvalReturnedToCustomer_isTerminal() throws Exception {
        String applyNo = applicationReadyForApproval("7");

        mockApprovalSystem.setAutoReturn("toCustomer");
        startService.start(applyNo, OP);
        outboxDispatcher.dispatchOnce();
        awaitStatus(applyNo, ApplyStatus.RETURNED_TO_CUSTOMER);
    }
}
