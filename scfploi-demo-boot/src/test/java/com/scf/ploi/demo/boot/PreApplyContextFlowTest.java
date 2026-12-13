package com.scf.ploi.demo.boot;

import com.scf.ploi.demo.application.preapply.PreApplyResultDTO;
import com.scf.ploi.demo.application.preapply.StandardPreApplyPipeline;
import com.scf.ploi.demo.application.preapply.channel.ChannelBHandler;
import com.scf.ploi.demo.application.preapply.channel.ChannelCHandler;
import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.context.PartnerBasicInfo;
import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.notify.PreApplyNotifyRegistry;
import com.scf.ploi.demo.application.preapply.service.PreApplyAttachmentService;
import com.scf.ploi.demo.application.preapply.service.PreApplyContractService;
import com.scf.ploi.demo.application.preapply.service.PreApplyEnrichmentService;
import com.scf.ploi.demo.application.preapply.service.PreApplyProjectService;
import com.scf.ploi.demo.application.preapply.service.StandardPreApplyProcessService;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.infrastructure.channel.ChannelBAdapter;
import com.scf.ploi.demo.infrastructure.channel.ChannelBNotifyAction;
import com.scf.ploi.demo.infrastructure.channel.ChannelCAdapter;
import com.scf.ploi.demo.infrastructure.channel.ChannelCNotifyAction;
import com.scf.ploi.demo.infrastructure.persistence.OperationLogRepositoryImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 用真实 Spring 事务和独立 H2 库验证公共预处理、渠道资料传递和提交后的通知。 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:preapply_context;MODE=MySQL;DB_CLOSE_DELAY=-1")
class PreApplyContextFlowTest {

    /** 预申请完整应用入口。 */
    @Autowired
    private StandardPreApplyPipeline pipeline;
    /** 用于检查实际提交或回滚后的申请。 */
    @Autowired
    private PreApplicationRepository repository;
    /** 核对审计实际收到的渠道补充结果。 */
    @Autowired
    private JdbcTemplate jdbc;
    /** 观察公共下载次数，验证与专属下载互斥。 */
    @SpyBean
    private PreApplyAttachmentService attachments;
    /** 观察渠道 B 接收到的上下文和事务状态。 */
    @SpyBean
    private ChannelBHandler channelB;
    /** 观察 B 端口的外部调用参数。 */
    @SpyBean
    private ChannelBAdapter partner;
    /** 观察渠道 C 的专属附件处理结果。 */
    @SpyBean
    private ChannelCHandler channelC;
    /** 渠道 C 文件接口可模拟下载返回值缺失。 */
    @SpyBean
    private ChannelCAdapter files;
    /** 只允许 A、B 调用的项目查询。 */
    @SpyBean
    private PreApplyProjectService projects;
    /** 只允许 A、C 调用的合同查询。 */
    @SpyBean
    private PreApplyContractService contracts;
    /** 观察公共后置处理的执行位置。 */
    @SpyBean
    private StandardPreApplyProcessService standardProcess;
    /** 资料核验通过后才会补充标准要素。 */
    @SpyBean
    private PreApplyEnrichmentService enrichment;
    /** 模拟审计异常，验证申请与流水同事务写入。 */
    @SpyBean
    private OperationLogRepositoryImpl audit;
    /** 验证实际注册的通知动作与渠道业务处理器相互独立。 */
    @Autowired
    private PreApplyNotifyRegistry notifyRegistry;
    /** 观察渠道 B 的提交时点和通知失败分支。 */
    @SpyBean
    private ChannelBNotifyAction notification;
    /** 观察渠道 C 的模拟消息通知，防止跨渠道误发。 */
    @SpyBean
    private ChannelCNotifyAction channelCNotification;

    /** 构造携带一份材料的申请，渠道 C 由具体场景决定是否补齐交易方式。 */
    private PreApplyCommand.PreApplyCommandBuilder request(String channel, String businessNo) {
        return PreApplyCommand.builder().channelCode(channel).channelBizNo(businessNo)
                .applicationTime(OffsetDateTime.parse("2026-12-01T09:30:00+08:00"))
                .customerNo("C001").customerName("申请客户").signingElementNo("SE001")
                .amount(new BigDecimal("100000")).currency("CNY")
                .startDate(LocalDate.of(2026, 12, 1)).endDate(LocalDate.of(2027, 12, 1))
                .attachment(new PreApplyCommand.FileReference("file-1", "demo-code"));
    }

    /** 未登记额外回执的渠道照常保存并返回标准结果，不会误用其他渠道的通知。 */
    @ParameterizedTest
    @ValueSource(strings = {"CHANNEL_A", "CHANNEL_D", "CHANNEL_E"})
    void standardResponseWithoutExtraNotification(String channel) {
        String businessNo = "NO-NOTIFY-" + channel;
        assertThat(notifyRegistry.find(channel)).isEmpty();

        PreApplyResultDTO result = pipeline.execute(request(channel, businessNo).build());

        assertThat(result.getStatus()).isEqualTo("PENDING_CONFIRM");
        assertThat(repository.findByChannelBizNo(channel, businessNo).get().getId().getValue())
                .isEqualTo(result.getPreApplyNo());
        verify(notification, never()).notify(any());
        verify(channelCNotification, never()).notify(any());
    }

    /** 渠道 A 按顺序复用两项公共查询，然后进入统一检查和申请要素补充。 */
    @Test
    void channelACombinesProjectAndContractServices() {
        pipeline.execute(request("CHANNEL_A", "CTX-A").build());

        ArgumentCaptor<PreApplyContext> capture = ArgumentCaptor.forClass(PreApplyContext.class);
        InOrder order = inOrder(projects, contracts, standardProcess, enrichment, audit);
        order.verify(projects).queryProjectInfo(capture.capture());
        PreApplyContext context = capture.getValue();
        order.verify(contracts).queryContractInfo(context);
        order.verify(standardProcess).process(context);
        order.verify(enrichment).enrichApplication(context);
        order.verify(audit).record(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    /** 无差异处理的渠道仍需执行全渠道统一检查。 */
    @Test
    void standardChannelCannotSkipFinalChecks() {
        pipeline.execute(request("CHANNEL_E", "CTX-E").build());

        verify(projects, never()).queryProjectInfo(any());
        verify(contracts, never()).queryContractInfo(any());
        verify(standardProcess).process(any());
        verify(enrichment).enrichApplication(any());
    }

    /** 通用下载、渠道补充共用实例，保存服务消费补充结果，通知时已能读到提交的流水。 */
    @Test
    void channelBEnrichesSharedContextBeforeTransaction() {
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return call.callRealMethod();
        }).when(channelB).process(any());
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThat(repository.findByChannelBizNo("CHANNEL_B", "CTX-B")).isPresent();
            return call.callRealMethod();
        }).when(notification).notify(any());

        PreApplyResultDTO result = pipeline.execute(request("CHANNEL_B", "CTX-B").build());

        ArgumentCaptor<PreApplyContext> capture = ArgumentCaptor.forClass(PreApplyContext.class);
        verify(attachments).downloadCommonFiles(capture.capture());
        PreApplyContext context = capture.getValue();
        InOrder order = inOrder(channelB, projects, partner, standardProcess, enrichment);
        order.verify(channelB).process(context);
        order.verify(projects).queryProjectInfo(context);
        order.verify(partner).queryBasicInfo(context.getCustomerChannelInfo().getPartnerCustomerNo());
        order.verify(standardProcess).process(context);
        order.verify(enrichment).enrichApplication(context);
        verify(contracts, never()).queryContractInfo(any());
        assertThat(context.getPartnerBasicInfo().getPartnerCustomerNo())
                .isEqualTo(context.getCustomerChannelInfo().getPartnerCustomerNo());
        assertThat(context.getDownloadedFiles()).singleElement()
                .satisfies(file -> assertThat(file.getLocalFileId()).isEqualTo("common-file-1"));
        assertThat(jdbc.queryForObject("select remark from t_operation_log where target_no = ?",
                String.class, result.getPreApplyNo())).contains("已补充接入方基本信息");
        verify(notification).notify(any());
        verify(channelCNotification, never()).notify(any());
    }

    /** 同一批附件只走渠道 C 的专属路径，聚合仍保存原始文件引用。 */
    @Test
    void channelCReplacesCommonDownload() {
        pipeline.execute(request("CHANNEL_C", "CTX-C").extension("tradeMode", "进口").build());

        verify(attachments, never()).downloadCommonFiles(any());
        ArgumentCaptor<PreApplyContext> capture = ArgumentCaptor.forClass(PreApplyContext.class);
        verify(channelC).process(capture.capture());
        verify(projects, never()).queryProjectInfo(any());
        InOrder order = inOrder(contracts, files, standardProcess);
        order.verify(contracts).queryContractInfo(capture.getValue());
        order.verify(files).download(any());
        order.verify(standardProcess).process(capture.getValue());
        assertThat(capture.getValue().getDownloadedFiles()).singleElement()
                .satisfies(file -> assertThat(file.getLocalFileId()).isEqualTo("channel-c-file-1"));
        assertThat(repository.findByChannelBizNo("CHANNEL_C", "CTX-C").get().getAttachments()).singleElement()
                .satisfies(file -> assertThat(file.getFileId()).isEqualTo("file-1"));
        // 仅触发渠道 C 自己的额外通知。
        verify(channelCNotification).notify(any());
        verify(notification, never()).notify(any());
    }

    /** 缺少交易方式时，两种下载都不应产生材料或预申请记录。 */
    @Test
    void channelCValidatesBeforeDownload() {
        assertThatThrownBy(() -> pipeline.execute(request("CHANNEL_C", "CTX-INVALID").build()))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("TRADE_MODE_REQUIRED");

        verify(attachments, never()).downloadCommonFiles(any());
        ArgumentCaptor<PreApplyContext> capture = ArgumentCaptor.forClass(PreApplyContext.class);
        verify(channelC).process(capture.capture());
        verify(contracts, never()).queryContractInfo(any());
        verify(files, never()).download(any());
        verify(standardProcess, never()).process(any());
        assertThat(capture.getValue().getDownloadedFiles()).isEmpty();
        assertThat(repository.findByChannelBizNo("CHANNEL_C", "CTX-INVALID")).isEmpty();
    }

    /** 选择查询基本资料的渠道收到空响应时，不得按默认渠道继续保存。 */
    @Test
    void missingPartnerResponseStopsBeforeSave() {
        doReturn(null).when(partner).queryBasicInfo(anyString());

        assertThatThrownBy(() -> pipeline.execute(request("CHANNEL_B", "CTX-EMPTY").build()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("未返回基本信息");
        verify(standardProcess, never()).process(any());
        verify(notification, never()).notify(any());
        assertThat(repository.findByChannelBizNo("CHANNEL_B", "CTX-EMPTY")).isEmpty();
    }

    /** 外部资料属于另一客户时，公共检查必须阻止后续补充、入库和通知。 */
    @Test
    void finalCheckRejectsMismatchedPartnerBeforeSave() {
        doReturn(new PartnerBasicInfo("OTHER", "示例项目")).when(partner).queryBasicInfo(anyString());

        assertThatThrownBy(() -> pipeline.execute(request("CHANNEL_B", "CTX-MISMATCH").build()))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("CUSTOMER_MISMATCH");
        verify(standardProcess).process(any());
        verify(enrichment, never()).enrichApplication(any());
        verify(notification, never()).notify(any());
        assertThat(repository.findByChannelBizNo("CHANNEL_B", "CTX-MISMATCH")).isEmpty();
    }

    /** 专属下载缺少本地文件标识时，统一资料校验拒绝入库。 */
    @Test
    void finalCheckRejectsEmptyDownloadResult() {
        doReturn(" ").when(files).download(any());

        assertThatThrownBy(() -> pipeline.execute(request("CHANNEL_C", "CTX-NOFILE")
                .extension("tradeMode", "进口").build()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("文件标识");
        verify(standardProcess).process(any());
        verify(enrichment, never()).enrichApplication(any());
        assertThat(repository.findByChannelBizNo("CHANNEL_C", "CTX-NOFILE")).isEmpty();
    }

    /** 审计抛出异常应回滚已经插入的预申请，并阻止回执。 */
    @Test
    void auditFailureRollsBackAndSkipsNotification() {
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            throw new IllegalStateException("审计失败");
        }).when(audit).record(anyString(), anyString(), anyString(), anyString(), anyString());

        assertThatThrownBy(() -> pipeline.execute(request("CHANNEL_B", "CTX-ROLLBACK").build()))
                .isInstanceOf(IllegalStateException.class).hasMessage("审计失败");
        assertThat(repository.findByChannelBizNo("CHANNEL_B", "CTX-ROLLBACK")).isEmpty();
        verify(notification, never()).notify(any());
    }

    /** 通知失败时调用方仍能感知异常，已提交的预申请不会被撤销。 */
    @Test
    void notificationFailureCannotUndoCommittedApplication() {
        doThrow(new IllegalStateException("通知失败")).when(notification).notify(any());

        assertThatThrownBy(() -> pipeline.execute(request("CHANNEL_B", "CTX-NOTIFY").build()))
                .isInstanceOf(IllegalStateException.class).hasMessage("通知失败");
        assertThat(repository.findByChannelBizNo("CHANNEL_B", "CTX-NOTIFY")).isPresent();
    }
}
