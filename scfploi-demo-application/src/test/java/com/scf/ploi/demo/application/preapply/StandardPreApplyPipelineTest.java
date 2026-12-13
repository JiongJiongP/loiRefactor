package com.scf.ploi.demo.application.preapply;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.application.preapply.channel.ChannelPreApplyHandler;
import com.scf.ploi.demo.application.preapply.channel.ChannelHandlerRegistry;
import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.command.StandardPreApplyCommandFactory;
import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.notify.PreApplyNotifyAction;
import com.scf.ploi.demo.application.preapply.notify.PreApplyNotifyContext;
import com.scf.ploi.demo.application.preapply.notify.PreApplyNotifyRegistry;
import com.scf.ploi.demo.application.preapply.notify.PreApplyNotifyService;
import com.scf.ploi.demo.application.preapply.service.PreApplyAttachmentService;
import com.scf.ploi.demo.application.preapply.service.PreApplyEnrichmentService;
import com.scf.ploi.demo.application.preapply.service.SavePreApplicationService;
import com.scf.ploi.demo.application.preapply.service.StandardPreApplyProcessService;
import com.scf.ploi.demo.application.preapply.service.StandardPreApplyPrepareService;
import com.scf.ploi.demo.application.preapply.validator.StandardPreApplyValidator;
import com.scf.ploi.demo.domain.preapply.model.CustomerChannelInfo;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplyStatus;
import com.scf.ploi.demo.domain.preapply.port.CustomerQueryPort;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** 直接提交应用层命令，验证字段解释、共用规则、写入及渠道处理。 */
class StandardPreApplyPipelineTest {

    /** 本次渠道提交时间，重推用例在此基础上使用较晚时间。 */
    private static final OffsetDateTime APPLICATION_TIME = OffsetDateTime.parse("2026-12-01T09:30:00+08:00");

    /** 以预申请号保存本次测试写入的聚合。 */
    private final Map<String, PreApplicationDO> store = new HashMap<>();
    /** 内存仓储保留同渠道流水号查重的语义。 */
    private final PreApplicationRepository repo = new PreApplicationRepository() {
        /** 按银行侧预申请号查找申请。 */
        @Override
        public Optional<PreApplicationDO> findById(PreApplyId id) {
            return store.values().stream().filter(p -> p.getId().getValue().equals(id.getValue())).findFirst();
        }

        /** 以渠道和申请 ID 识别重推。 */
        @Override
        public Optional<PreApplicationDO> findByChannelBizNo(String channelCode, String channelBizNo) {
            return store.values().stream()
                    .filter(p -> p.getChannelCode().equals(channelCode) && p.getChannelBizNo().equals(channelBizNo))
                    .findFirst();
        }

        /** 保存本次首推或更新原申请。 */
        @Override
        public void save(PreApplicationDO preApplication) {
            store.put(preApplication.getId().getValue(), preApplication);
        }
    };

    /** 按分计价的渠道策略。 */
    private final ChannelPreApplyHandler channel = mock(ChannelPreApplyHandler.class);
    /** 区分本地校验失败、客户未登记和客户系统故障。 */
    private final CustomerQueryPort customerQuery = mock(CustomerQueryPort.class);
    /** 验证校验失败的申请不会发送通知。 */
    private final PreApplyNotifyAction notifyAction = mock(PreApplyNotifyAction.class);
    /** 直接从应用层入口验证完整处理顺序。 */
    private StandardPreApplyPipeline pipeline;

    /** 模拟以分计价的渠道，直接调用用例也应执行单位换算。 */
    @BeforeEach
    void setUp() {
        when(channel.channelCode()).thenReturn("FAKE_A");
        when(channel.interpretAmount(new BigDecimal("100000"))).thenReturn(new BigDecimal("1000"));
        ChannelHandlerRegistry resolver = new ChannelHandlerRegistry(Collections.singletonList(channel));
        when(notifyAction.channelCode()).thenReturn("FAKE_A");
        when(customerQuery.queryCustomer("C001")).thenReturn(Optional.of(new CustomerInfo("C001", "主数据名称")));
        when(customerQuery.queryChannelInfo("C001", "FAKE_A")).thenReturn(new CustomerChannelInfo("FAKE_A", "P001"));
        StandardPreApplyValidator validator = new StandardPreApplyValidator();
        PreApplyAttachmentService attachments = new PreApplyAttachmentService();
        StandardPreApplyPrepareService prepareService = new StandardPreApplyPrepareService(
                validator, new StandardPreApplyCommandFactory(), customerQuery, attachments);
        pipeline = new StandardPreApplyPipeline(prepareService, resolver,
                new StandardPreApplyProcessService(validator, attachments, new PreApplyEnrichmentService()),
                new SavePreApplicationService(repo, mock(OperationLogPort.class)),
                new PreApplyNotifyService(new PreApplyNotifyRegistry(Collections.singletonList(notifyAction))));
    }

    /** 构造一笔以渠道原始单位提交的预申请。 */
    private PreApplyCommand command(String businessNo) {
        return command(businessNo, "C001", "SE001", APPLICATION_TIME);
    }

    /** 允许调用方变更客户号、签约要素号和申请时间以覆盖校验及重推。 */
    private PreApplyCommand command(String businessNo, String customerNo, String signingElementNo,
                                    OffsetDateTime applicationTime) {
        return commandBuilder(businessNo, customerNo, signingElementNo, applicationTime).build();
    }

    /** 复用公共报文，可按场景追加文件引用。 */
    private PreApplyCommand.PreApplyCommandBuilder commandBuilder(String businessNo, String customerNo,
                                                                  String signingElementNo, OffsetDateTime applicationTime) {
        return PreApplyCommand.builder()
                .channelCode("FAKE_A")
                .channelBizNo(businessNo)
                .applicationTime(applicationTime)
                .customerNo(customerNo)
                .customerName("客户A")
                .amount(new BigDecimal("100000"))
                .currency("CNY")
                .startDate(LocalDate.of(2026, 12, 1))
                .endDate(LocalDate.of(2027, 12, 1))
                .guaranteeType("履约保函")
                .signingElementNo(signingElementNo);
    }

    /** 首推只换算一次金额，以元保存为待确认，并向接入方发送首推动作。 */
    @Test
    void fakeA_createsPendingConfirm() {
        PreApplyResultDTO r = pipeline.execute(command("BIZ-1"));

        assertThat(r.getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM.name());
        PreApplicationDO saved = store.get(r.getPreApplyNo());
        assertThat(saved).isNotNull();
        assertThat(saved.getCustomer().getCustomerNo()).isEqualTo("C001");
        verify(customerQuery).queryCustomer("C001");
        verify(channel).interpretAmount(new BigDecimal("100000"));
        assertThat(saved.getAmount().getAmount()).isEqualByComparingTo("1000");
        verify(notifyAction).notify(new PreApplyNotifyContext(saved, "PRE_APPLY"));
    }

    /** 未登记渠道在字段解释前被拒绝，不能绕过渠道检查进入标准流程。 */
    @Test
    void unknownChannel_rejectedBeforeValidation() {
        PreApplyCommand input = PreApplyCommand.builder().channelCode("UNKNOWN").build();

        assertThatThrownBy(() -> pipeline.execute(input))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("CHANNEL_UNSUPPORTED");
        verifyNoInteractions(customerQuery);
        assertThat(store).isEmpty();
        verify(channel, never()).process(any());
    }

    /** 渠道处理直接复用客户和关联查询结果，无附件时不产生下载记录，也不覆盖报文客户名。 */
    @Test
    void handlerReceivesCustomerAndRelationOnce() {
        PreApplyResultDTO result = pipeline.execute(command("BIZ-3"));

        ArgumentCaptor<PreApplyContext> capture = ArgumentCaptor.forClass(PreApplyContext.class);
        verify(channel).process(capture.capture());
        PreApplyContext context = capture.getValue();
        assertThat(context.getCustomerInfo().getCustomerName()).isEqualTo("主数据名称");
        assertThat(context.getCustomerChannelInfo().getPartnerCustomerNo()).isEqualTo("P001");
        assertThat(context.getDownloadedFiles()).isEmpty();
        assertThat(store.get(result.getPreApplyNo()).getCustomer().getCustomerName()).isEqualTo("客户A");
        verify(customerQuery).queryCustomer("C001");
        verify(customerQuery).queryChannelInfo("C001", "FAKE_A");
        verifyNoMoreInteractions(customerQuery);
    }

    /** 选择专属下载但遗漏处理时，禁止把有附件的申请保存成无附件申请。 */
    @Test
    void missingCustomDownloadsRejectsSave() {
        when(channel.usesCustomDownload()).thenReturn(true);
        PreApplyCommand input = commandBuilder("BIZ-MISSING-FILE", "C001", "SE001", APPLICATION_TIME)
                .attachment(new PreApplyCommand.FileReference("file-1", "demo-code")).build();

        assertThatThrownBy(() -> pipeline.execute(input))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("附件尚未处理");
        assertThat(store).isEmpty();
        verify(notifyAction, never()).notify(any());
    }

    /** 退回后重推沿用预申请编号，恢复待确认并发送重推动作。 */
    @Test
    void repush_fromReturned_backToPendingConfirm() {
        PreApplyResultDTO first = pipeline.execute(command("BIZ-4"));
        PreApplicationDO p = store.get(first.getPreApplyNo());
        p.reviewRejected(com.scf.ploi.demo.domain.shared.Operator.system(), "材料不全");
        store.put(p.getId().getValue(), p);

        OffsetDateTime repushTime = APPLICATION_TIME.plusDays(1);
        PreApplyResultDTO again = pipeline.execute(command("BIZ-4", "C001", "SE001", repushTime));

        assertThat(again.getPreApplyNo()).isEqualTo(first.getPreApplyNo());
        assertThat(again.getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM.name());
        assertThat(store.get(again.getPreApplyNo()).getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM);
        assertThat(p.getApplicationTime()).isEqualTo(repushTime);
        // 退回后的重推也要重新确认客户仍然存在。
        verify(customerQuery, times(2)).queryCustomer("C001");
        verify(notifyAction).notify(new PreApplyNotifyContext(p, "PRE_APPLY_REPUSH"));
    }

    /** 已确认的预申请拒绝重推。 */
    @Test
    void repush_confirmed_throws() {
        PreApplyResultDTO first = pipeline.execute(command("BIZ-5"));
        PreApplicationDO p = store.get(first.getPreApplyNo());
        p.reviewPassed(com.scf.ploi.demo.domain.shared.Operator.system());
        store.put(p.getId().getValue(), p);

        assertThatThrownBy(() -> pipeline.execute(command("BIZ-5")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
    }

    /** 待确认时重复推送须返回重复错误，且渠道只收到首次推送的通知。 */
    @Test
    void push_duplicatePendingConfirm_throws() {
        PreApplyResultDTO first = pipeline.execute(command("BIZ-6"));

        assertThatThrownBy(() -> pipeline.execute(command("BIZ-6")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("DUPLICATE_PUSH");
        verify(notifyAction).channelCode();
        verify(notifyAction).notify(new PreApplyNotifyContext(store.get(first.getPreApplyNo()), "PRE_APPLY"));
        verifyNoMoreInteractions(notifyAction);
    }

    /** 缺失、空白或超过 32 位的客户号在金额换算和客户查询之前被拒绝。 */
    @Test
    void invalidCustomerNo_rejectedBeforeConversionAndLookup() {
        for (String customerNo : new String[]{null, "  ", "123456789012345678901234567890123"}) {
            PreApplyCommand input = command("BIZ-8", customerNo, "SE001", APPLICATION_TIME);
            assertThatThrownBy(() -> pipeline.execute(input))
                    .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        }
        // 注册表初始化时仅读取一次渠道编码，不应调用金额策略。
        verify(channel).channelCode();
        verifyNoMoreInteractions(channel);
        verifyNoInteractions(customerQuery);
        assertThat(store).isEmpty();
    }

    /** 按渠道换算后精度不合法时，应由金额值对象拒绝，避免无效的客户查询。 */
    @Test
    void invalidConvertedAmount_skipsCustomerLookup() {
        when(channel.interpretAmount(new BigDecimal("100000"))).thenReturn(new BigDecimal("1.001"));

        assertThatThrownBy(() -> pipeline.execute(command("BIZ-AMOUNT")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        verifyNoInteractions(customerQuery);
        assertThat(store).isEmpty();
    }

    /** 客户未登记时不执行渠道处理、不写库、不发送渠道通知。 */
    @Test
    void unknownCustomer_stopsBeforeChannelExtension() {
        PreApplyCommand input = command("BIZ-UNKNOWN", "C999", "SE001", APPLICATION_TIME);
        assertThatThrownBy(() -> pipeline.execute(input))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("CUSTOMER_NOT_FOUND");
        verify(customerQuery).queryCustomer("C999");
        verifyNoMoreInteractions(customerQuery);
        verify(channel, never()).process(any());
        assertThat(store).isEmpty();
        // 通知注册表只读取渠道编码，未发送业务通知。
        verify(notifyAction).channelCode();
        verifyNoMoreInteractions(notifyAction);
    }

    /** 查询超时应保留原故障，不能误报为客户不存在。 */
    @Test
    void customerLookupFailure_propagatesWithoutSaving() {
        RuntimeException timeout = new RuntimeException("客户查询超时");
        when(customerQuery.queryCustomer("C001")).thenThrow(timeout);

        assertThatThrownBy(() -> pipeline.execute(command("BIZ-TIMEOUT"))).isSameAs(timeout);
        verify(channel, never()).process(any());
        assertThat(store).isEmpty();
    }

    /** 缺少签约要素号的标准命令应在落库前被拒绝。 */
    @Test
    void missingSigningElementNo_rejectedBeforeSave() {
        PreApplyCommand input = command("BIZ-9", "C001", null, APPLICATION_TIME);

        assertThatThrownBy(() -> pipeline.execute(input))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        verifyNoInteractions(customerQuery);
        assertThat(store).isEmpty();
    }
}
