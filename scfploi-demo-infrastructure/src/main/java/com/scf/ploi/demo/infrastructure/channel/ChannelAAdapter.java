package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.channel.ChannelPreApplyAdapter;
import com.scf.ploi.demo.application.channel.StandardPreApplyCommand;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 渠道 A：标准报文，字段直映。
 */
@Component
public class ChannelAAdapter implements ChannelPreApplyAdapter {

    @Override
    public String channelCode() {
        return "CHANNEL_A";
    }

    @Override
    public StandardPreApplyCommand toStandard(L601RequestDTO raw) {
        Map<String, Object> b = raw.getBody();
        return new StandardPreApplyCommand(raw.getChannelCode(), raw.getChannelBizNo(),
                new CustomerInfo(str(b, "customerNo"), str(b, "customerName")),
                Money.of(str(b, "amount"), str(b, "currency")),
                DateRange.of(LocalDate.parse(str(b, "startDate")), LocalDate.parse(str(b, "endDate"))),
                str(b, "guaranteeType"), attachments(b), str(b, "signingElementNo"),
                new HashMap<>());
    }

    protected static String str(Map<String, Object> b, String key) {
        Object v = b.get(key);
        return v == null ? null : String.valueOf(v);
    }

    @SuppressWarnings("unchecked")
    protected static List<Attachment> attachments(Map<String, Object> b) {
        List<Attachment> list = new ArrayList<>();
        Object v = b.get("attachments");
        if (v instanceof List) {
            for (Object item : (List<Object>) v) {
                if (item instanceof Map) {
                    Map<String, Object> m = (Map<String, Object>) item;
                    list.add(new Attachment(str(m, "fileName"), str(m, "fileUrl")));
                }
            }
        }
        return list;
    }
}
