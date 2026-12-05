package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.channel.StandardPreApplyCommand;
import com.scf.ploi.demo.application.channel.StandardPreApplyContext;
import com.scf.ploi.demo.domain.shared.BusinessException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChannelAdapterTest {

    private L601RequestDTO bodyRequest(String channel, Map<String, Object> body) {
        L601RequestDTO dto = new L601RequestDTO();
        dto.setChannelCode(channel);
        dto.setChannelBizNo("BIZ-1");
        dto.setBody(body);
        return dto;
    }

    @Test
    void channelB_convertsFenAndDate() {
        Map<String, Object> body = new HashMap<>();
        body.put("customerNo", "C001");
        body.put("customerName", "客户A");
        body.put("amtInFen", "100000");
        body.put("startDateStr", "20261201");
        body.put("endDateStr", "20271201");
        body.put("guaranteeType", "履约保函");
        body.put("signingElementNo", "SE001");
        body.put("attachments", java.util.Arrays.asList("http://img/1.pdf"));

        StandardPreApplyCommand cmd = new ChannelBAdapter().toStandard(bodyRequest("CHANNEL_B", body));

        assertThat(cmd.getAmount().getAmount()).isEqualByComparingTo("1000.00");
        assertThat(cmd.getPeriod().getStart()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(cmd.getAttachments()).hasSize(1);
    }

    @Test
    void channelA_directMapping() {
        Map<String, Object> body = new HashMap<>();
        body.put("customerNo", "C001");
        body.put("customerName", "客户A");
        body.put("amount", "100000");
        body.put("currency", "CNY");
        body.put("startDate", "2026-12-01");
        body.put("endDate", "2027-12-01");
        body.put("guaranteeType", "履约保函");
        body.put("signingElementNo", "SE001");

        StandardPreApplyCommand cmd = new ChannelAAdapter().toStandard(bodyRequest("CHANNEL_A", body));

        assertThat(cmd.getAmount().getAmount()).isEqualByComparingTo("100000");
        assertThat(cmd.getCustomer().getCustomerNo()).isEqualTo("C001");
    }

    @Test
    void channelC_missingTradeMode_throws() {
        ChannelCExtPoint extPoint = new ChannelCExtPoint();
        StandardPreApplyCommand cmd = new ChannelCAdapter().toStandard(bodyRequest("CHANNEL_C",
                minimalBody()));

        assertThatThrownBy(() -> extPoint.beforeSave(new StandardPreApplyContext(cmd, new HashMap<>())))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("TRADE_MODE_REQUIRED");
    }

    @Test
    void channelC_withTradeMode_passes() {
        ChannelCExtPoint extPoint = new ChannelCExtPoint();
        Map<String, Object> body = minimalBody();
        body.put("tradeMode", "进口信用证");
        StandardPreApplyCommand cmd = new ChannelCAdapter().toStandard(bodyRequest("CHANNEL_C", body));
        StandardPreApplyContext ctx = new StandardPreApplyContext(cmd, new HashMap<>());

        extPoint.beforeSave(ctx);

        assertThat(ctx.getExt().get("tradeMode")).isEqualTo("进口信用证");
    }

    private Map<String, Object> minimalBody() {
        Map<String, Object> body = new HashMap<>();
        body.put("customerNo", "C001");
        body.put("customerName", "客户A");
        body.put("amount", "100000");
        body.put("currency", "CNY");
        body.put("startDate", "2026-12-01");
        body.put("endDate", "2027-12-01");
        body.put("guaranteeType", "履约保函");
        body.put("signingElementNo", "SE001");
        return body;
    }
}
