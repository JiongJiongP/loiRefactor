package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.channel.ChannelPreApplyAdapter;
import com.scf.ploi.demo.application.channel.ChannelResolver;
import com.scf.ploi.demo.application.channel.StandardPreApplyCommand;
import com.scf.ploi.demo.domain.shared.BusinessException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 新增渠道 D / E 的解析正确性 + ChannelResolver 注册表路由匹配准确性。
 */
class ChannelAdditionalAdapterTest {

    private L601RequestDTO bodyRequest(String channel, Map<String, Object> body) {
        L601RequestDTO dto = new L601RequestDTO();
        dto.setChannelCode(channel);
        dto.setChannelBizNo("BIZ-1");
        dto.setBody(body);
        return dto;
    }

    @Test
    void channelD_convertsWanYuanDateAndAttachments() {
        Map<String, Object> body = new HashMap<>();
        body.put("custNo", "C100");
        body.put("custName", "客户D");
        body.put("amountInWan", "100");
        body.put("startDate", "2026/12/01");
        body.put("endDate", "2027/12/01");
        body.put("guaranteeType", "履约保函");
        body.put("signingElementNo", "SE-D");
        body.put("attachments", "合同.pdf|http://img/1.pdf;授权书.pdf|http://img/2.pdf");

        StandardPreApplyCommand cmd = new ChannelDAdapter().normalize(bodyRequest("CHANNEL_D", body));

        assertThat(cmd.getCustomer().getCustomerNo()).isEqualTo("C100");
        assertThat(cmd.getAmount().getAmount()).isEqualByComparingTo("1000000.00"); // 100万 -> 100万元
        assertThat(cmd.getPeriod().getStart()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(cmd.getAttachments()).hasSize(2);
        assertThat(cmd.getAttachments().get(0).getFileName()).isEqualTo("合同.pdf");
        assertThat(cmd.getAttachments().get(1).getFileUrl()).isEqualTo("http://img/2.pdf");
    }

    @Test
    void channelE_stripsCommaParsesTimestampAndUnderscoreAttachments() {
        Map<String, Object> body = new HashMap<>();
        body.put("customerNo", "C200");
        body.put("customerName", "客户E");
        body.put("amount", "1,000,000");
        body.put("currency", "CNY");
        body.put("startTime", "2026-12-01 08:30:00");
        body.put("endTime", "2027-12-01 08:30:00");
        body.put("guaranteeType", "履约保函");
        body.put("signingElementNo", "SE-E");

        Map<String, Object> att = new HashMap<>();
        att.put("file_name", "a.pdf");
        att.put("file_url", "http://img/a.pdf");
        body.put("attachments", Arrays.asList(att));

        StandardPreApplyCommand cmd = new ChannelEAdapter().normalize(bodyRequest("CHANNEL_E", body));

        assertThat(cmd.getAmount().getAmount()).isEqualByComparingTo("1000000");
        assertThat(cmd.getPeriod().getStart()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(cmd.getAttachments()).hasSize(1);
        assertThat(cmd.getAttachments().get(0).getFileName()).isEqualTo("a.pdf");
        assertThat(cmd.getAttachments().get(0).getFileUrl()).isEqualTo("http://img/a.pdf");
    }

    @Test
    void resolver_routesByChannelCode() {
        ChannelResolver resolver = new ChannelResolver(
                Arrays.asList(new ChannelDAdapter(), new ChannelEAdapter()));

        ChannelPreApplyAdapter d = resolver.resolve("CHANNEL_D");
        ChannelPreApplyAdapter e = resolver.resolve("CHANNEL_E");

        assertThat(d).isInstanceOf(ChannelDAdapter.class);
        assertThat(e).isInstanceOf(ChannelEAdapter.class);
        assertThat(d.channelCode()).isEqualTo("CHANNEL_D");
        assertThat(e.channelCode()).isEqualTo("CHANNEL_E");
    }

    @Test
    void resolver_unknownChannel_throws() {
        ChannelResolver resolver = new ChannelResolver(
                Arrays.asList(new ChannelDAdapter(), new ChannelEAdapter()));

        assertThatThrownBy(() -> resolver.resolve("CHANNEL_X"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("CHANNEL_UNSUPPORTED");
    }

    @Test
    void defaultNormalize_fallsBackToStandardFieldMapping() {
        // 仅声明渠道编码、不重写 normalize 的适配器，应自动走接口默认标准字段直映逻辑
        ChannelPreApplyAdapter bare = new ChannelPreApplyAdapter() {
            @Override
            public String channelCode() {
                return "CHANNEL_STD";
            }
        };

        Map<String, Object> body = new HashMap<>();
        body.put("customerNo", "C300");
        body.put("customerName", "标准客户");
        body.put("amount", "500000");
        body.put("currency", "CNY");
        body.put("startDate", "2026-12-01");
        body.put("endDate", "2027-12-01");
        body.put("guaranteeType", "履约保函");
        body.put("signingElementNo", "SE-STD");

        StandardPreApplyCommand cmd = bare.normalize(bodyRequest("CHANNEL_STD", body));

        assertThat(cmd.getCustomer().getCustomerNo()).isEqualTo("C300");
        assertThat(cmd.getAmount().getAmount()).isEqualByComparingTo("500000");
        assertThat(cmd.getPeriod().getStart()).isEqualTo(LocalDate.of(2026, 12, 1));
    }
}
