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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 渠道 E：差异报文——金额带千分位逗号、日期带时分秒（yyyy-MM-dd HH:mm:ss）、
 * 附件字段下划线命名（file_name/file_url）。差异全部吸收在此适配器内，标准层无感知。
 */
@Component
public class ChannelEAdapter implements ChannelPreApplyAdapter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public String channelCode() {
        return "CHANNEL_E";
    }

    @Override
    public StandardPreApplyCommand normalize(L601RequestDTO raw) {
        Map<String, Object> b = raw.getBody();
        return new StandardPreApplyCommand(raw.getChannelCode(), raw.getChannelBizNo(),
                new CustomerInfo(ChannelPreApplyAdapter.readString(b, "customerNo"),
                        ChannelPreApplyAdapter.readString(b, "customerName")),
                Money.of(stripComma(ChannelPreApplyAdapter.readString(b, "amount")),
                        ChannelPreApplyAdapter.readString(b, "currency")),
                DateRange.of(LocalDate.parse(ChannelPreApplyAdapter.readString(b, "startTime"), DATE),
                        LocalDate.parse(ChannelPreApplyAdapter.readString(b, "endTime"), DATE)),
                ChannelPreApplyAdapter.readString(b, "guaranteeType"), mapAttachments(b),
                ChannelPreApplyAdapter.readString(b, "signingElementNo"),
                new HashMap<>());
    }

    /** 金额 "1,000,000" 去千分位逗号后再交给 Money 值对象。 */
    private String stripComma(String s) {
        return s == null ? null : s.replace(",", "");
    }

    @SuppressWarnings("unchecked")
    private List<Attachment> mapAttachments(Map<String, Object> b) {
        List<Attachment> list = new ArrayList<>();
        Object v = b.get("attachments");
        if (v instanceof List) {
            for (Object item : (List<Object>) v) {
                if (item instanceof Map) {
                    Map<String, Object> m = (Map<String, Object>) item;
                    list.add(new Attachment(ChannelPreApplyAdapter.readString(m, "file_name"),
                            ChannelPreApplyAdapter.readString(m, "file_url")));
                }
            }
        }
        return list;
    }
}
