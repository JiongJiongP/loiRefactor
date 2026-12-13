package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplyStatus;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 管道测试用 fake 适配器（application 模块看不到 infrastructure 的真实适配器）：
 * FAKE_A 标准字段直映；FAKE_B 金额单位分 + 日期 yyyyMMdd。
 */
class StandardPreApplyPipelineTest {

    static class FakeAAdapter implements ChannelPreApplyAdapter {
        @Override
        public String channelCode() {
            return "FAKE_A";
        }

        @Override
        public StandardPreApplyCommand normalize(L601RequestDTO raw) {
            Map<String, Object> b = raw.getBody();
            return new StandardPreApplyCommand(raw.getChannelCode(), raw.getChannelBizNo(),
                    new CustomerInfo((String) b.get("customerNo"), (String) b.get("customerName")),
                    Money.of((String) b.get("amount"), (String) b.get("currency")),
                    DateRange.of(LocalDate.parse((String) b.get("startDate")),
                            LocalDate.parse((String) b.get("endDate"))),
                    (String) b.get("guaranteeType"), new ArrayList<>(), (String) b.get("signingElementNo"),
                    new HashMap<>());
        }
    }

    static class FakeBAdapter implements ChannelPreApplyAdapter {
        @Override
        public String channelCode() {
            return "FAKE_B";
        }

        @Override
        public StandardPreApplyCommand normalize(L601RequestDTO raw) {
            Map<String, Object> b = raw.getBody();
            return new StandardPreApplyCommand(raw.getChannelCode(), raw.getChannelBizNo(),
                    new CustomerInfo((String) b.get("customerNo"), (String) b.get("customerName")),
                    Money.of(new java.math.BigDecimal((String) b.get("amtInFen"))
                            .divide(new java.math.BigDecimal("100")), "CNY"),
                    DateRange.of(parseDate((String) b.get("startDateStr")), parseDate((String) b.get("endDateStr"))),
                    (String) b.get("guaranteeType"), new ArrayList<>(), (String) b.get("signingElementNo"),
                    new HashMap<>());
        }

        private LocalDate parseDate(String s) {
            return LocalDate.parse(s, java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        }
    }

    static class FakeExtPoint implements ChannelExtPoint {
        final AtomicInteger beforeSaveCalls = new AtomicInteger();

        @Override
        public String channelCode() {
            return "FAKE_A";
        }

        @Override
        public void beforeSave(StandardPreApplyContext ctx) {
            beforeSaveCalls.incrementAndGet();
        }
    }

    private final Map<String, PreApplicationDO> store = new HashMap<>();
    private final PreApplicationRepository repo = new PreApplicationRepository() {
        @Override
        public Optional<PreApplicationDO> findById(PreApplyId id) {
            return store.values().stream().filter(p -> p.getId().getValue().equals(id.getValue())).findFirst();
        }

        @Override
        public Optional<PreApplicationDO> findByChannelBizNo(String channelCode, String channelBizNo) {
            return store.values().stream()
                    .filter(p -> p.getChannelCode().equals(channelCode) && p.getChannelBizNo().equals(channelBizNo))
                    .findFirst();
        }

        @Override
        public void save(PreApplicationDO preApplication) {
            store.put(preApplication.getId().getValue(), preApplication);
        }
    };

    private FakeExtPoint extPoint = new FakeExtPoint();
    private final PreApplyNotifyAction notifyAction = mock(PreApplyNotifyAction.class);
    private StandardPreApplyPipeline pipeline;

    /** 装配两种渠道适配器，注册 FAKE_A 通知以验证渠道路由和动作。 */
    @BeforeEach
    void setUp() {
        ChannelResolver resolver = new ChannelResolver(
                Arrays.asList(new FakeAAdapter(), new FakeBAdapter()));
        ChannelExtPointRegistry registry = new ChannelExtPointRegistry(Arrays.asList(extPoint));
        when(notifyAction.channelCode()).thenReturn("FAKE_A");
        pipeline = new StandardPreApplyPipeline(resolver, registry, new StandardPreApplyValidator(),
                new SavePreApplicationService(repo, mock(OperationLogPort.class)),
                new PreApplyNotifyRegistry(Collections.singletonList(notifyAction)));
    }

    private L601RequestDTO req(String channel, String bizNo) {
        L601RequestDTO dto = new L601RequestDTO();
        dto.setChannelCode(channel);
        dto.setChannelBizNo(bizNo);
        Map<String, Object> body = new HashMap<>();
        body.put("customerNo", "C001");
        body.put("customerName", "客户A");
        body.put("amount", "100000");
        body.put("currency", "CNY");
        body.put("startDate", "2026-12-01");
        body.put("endDate", "2027-12-01");
        body.put("guaranteeType", "履约保函");
        body.put("signingElementNo", "SE001");
        dto.setBody(body);
        return dto;
    }

    /** 首推保存为待确认，并向接入方发送首推动作。 */
    @Test
    void fakeA_createsPendingConfirm() {
        PreApplyResultDTO r = pipeline.execute(req("FAKE_A", "BIZ-1"));

        assertThat(r.getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM.name());
        PreApplicationDO saved = store.get(r.getPreApplyNo());
        assertThat(saved).isNotNull();
        assertThat(saved.getCustomer().getCustomerNo()).isEqualTo("C001");
        verify(notifyAction).notify(new PreApplyNotifyContext(saved, "PRE_APPLY"));
    }

    @Test
    void fakeB_convertsFenAndDate() {
        L601RequestDTO dto = req("FAKE_B", "BIZ-2");
        dto.getBody().put("amtInFen", "10000000");
        dto.getBody().remove("amount");
        dto.getBody().put("startDateStr", "20261201");
        dto.getBody().remove("startDate");
        dto.getBody().put("endDateStr", "20271201");
        dto.getBody().remove("endDate");

        PreApplyResultDTO r = pipeline.execute(dto);

        PreApplicationDO saved = store.get(r.getPreApplyNo());
        assertThat(saved.getAmount().getAmount()).isEqualByComparingTo("100000.00");
        assertThat(saved.getPeriod().getStart()).isEqualTo(LocalDate.of(2026, 12, 1));
    }

    @Test
    void extPoint_beforeSave_invoked() {
        pipeline.execute(req("FAKE_A", "BIZ-3"));

        assertThat(extPoint.beforeSaveCalls.get()).isEqualTo(1);
    }

    /** 退回后重推沿用预申请编号，恢复待确认并发送重推动作。 */
    @Test
    void repush_fromReturned_backToPendingConfirm() {
        PreApplyResultDTO first = pipeline.execute(req("FAKE_A", "BIZ-4"));
        PreApplicationDO p = store.get(first.getPreApplyNo());
        p.reviewRejected(com.scf.ploi.demo.domain.shared.Operator.system(), "材料不全");
        store.put(p.getId().getValue(), p);

        PreApplyResultDTO again = pipeline.execute(req("FAKE_A", "BIZ-4"));

        assertThat(again.getPreApplyNo()).isEqualTo(first.getPreApplyNo());
        assertThat(again.getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM.name());
        assertThat(store.get(again.getPreApplyNo()).getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM);
        verify(notifyAction).notify(new PreApplyNotifyContext(p, "PRE_APPLY_REPUSH"));
    }

    @Test
    void repush_confirmed_throws() {
        PreApplyResultDTO first = pipeline.execute(req("FAKE_A", "BIZ-5"));
        PreApplicationDO p = store.get(first.getPreApplyNo());
        p.reviewPassed(com.scf.ploi.demo.domain.shared.Operator.system());
        store.put(p.getId().getValue(), p);

        assertThatThrownBy(() -> pipeline.execute(req("FAKE_A", "BIZ-5")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("ILLEGAL_STATE");
    }

    /** 待确认时重复推送须返回重复错误，且渠道只收到首次推送的通知。 */
    @Test
    void push_duplicatePendingConfirm_throws() {
        PreApplyResultDTO first = pipeline.execute(req("FAKE_A", "BIZ-6"));

        assertThatThrownBy(() -> pipeline.execute(req("FAKE_A", "BIZ-6")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("DUPLICATE_PUSH");
        verify(notifyAction).channelCode();
        verify(notifyAction).notify(new PreApplyNotifyContext(store.get(first.getPreApplyNo()), "PRE_APPLY"));
        verifyNoMoreInteractions(notifyAction);
    }

    @Test
    void unsupportedChannel_throws() {
        assertThatThrownBy(() -> pipeline.execute(req("NO_SUCH_CHANNEL", "BIZ-7")))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("CHANNEL_UNSUPPORTED");
    }

    @Test
    void missingCustomerNo_rejectedBeforeSave() {
        L601RequestDTO dto = req("FAKE_A", "BIZ-8");
        dto.getBody().remove("customerNo");

        // 标准层必填校验：缺客户号的预申请不得落库（否则卡死后续正式申请）
        assertThatThrownBy(() -> pipeline.execute(dto))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        assertThat(store).isEmpty();
    }

    @Test
    void missingSigningElementNo_rejectedBeforeSave() {
        L601RequestDTO dto = req("FAKE_A", "BIZ-9");
        dto.getBody().remove("signingElementNo");

        assertThatThrownBy(() -> pipeline.execute(dto))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("INVALID_PARAM");
        assertThat(store).isEmpty();
    }
}
