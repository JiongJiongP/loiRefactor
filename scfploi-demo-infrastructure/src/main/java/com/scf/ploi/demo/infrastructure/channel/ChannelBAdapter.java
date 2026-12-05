package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.channel.ChannelPreApplyAdapter;
import com.scf.ploi.demo.application.channel.StandardPreApplyCommand;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 渠道 B：差异报文——金额单位"分"、日期 yyyyMMdd、附件为 URL 字符串列表（字段名不同）。
 * 差异全部被吸收在此适配器内，标准层无感知。
 */
@Component
public class ChannelBAdapter implements ChannelPreApplyAdapter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Override
    public String channelCode() {
        return "CHANNEL_B";
    }

    @Override
    public StandardPreApplyCommand toStandard(L601RequestDTO raw) {
        Map<String, Object> b = raw.getBody();
        return new StandardPreApplyCommand(raw.getChannelCode(), raw.getChannelBizNo(),
                new CustomerInfo(str(b, "customerNo"), str(b, "customerName")),
                Money.of(new BigDecimal(str(b, "amtInFen")).divide(new BigDecimal("100")), "CNY"),
                DateRange.of(LocalDate.parse(str(b, "startDateStr"), DATE),
                        LocalDate.parse(str(b, "endDateStr"), DATE)),
                str(b, "guaranteeType"), urlAttachments(b), str(b, "signingElementNo"),
                new HashMap<>());
    }

    @SuppressWarnings("unchecked")
    private List<Attachment> urlAttachments(Map<String, Object> b) {
        List<Attachment> list = new ArrayList<>();
        Object v = b.get("attachments");
        if (v instanceof List) {
            int i = 0;
            for (Object url : (List<Object>) v) {
                list.add(new Attachment("附件" + (++i), String.valueOf(url)));
            }
        }
        return list;
    }

    private String str(Map<String, Object> b, String key) {
        Object v = b.get(key);
        return v == null ? null : String.valueOf(v);
    }
}
