package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.application.channel.ChannelPreApplyAdapter;
import com.scf.ploi.demo.application.channel.StandardPreApplyCommand;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.ErrorCode;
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
 * 渠道 D：差异报文——金额单位「万元」、日期 yyyy/MM/dd、附件为 "文件名|URL;文件名|URL" 分号分隔串、
 * 客户字段名不同（custNo/custName）。差异全部吸收在此适配器内，标准层无感知。
 */
@Component
public class ChannelDAdapter implements ChannelPreApplyAdapter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    @Override
    public String channelCode() {
        return "CHANNEL_D";
    }

    @Override
    public StandardPreApplyCommand normalize(L601RequestDTO raw) {
        Map<String, Object> b = raw.getBody();
        return new StandardPreApplyCommand(raw.getChannelCode(), raw.getChannelBizNo(),
                new CustomerInfo(ChannelPreApplyAdapter.readString(b, "custNo"),
                        ChannelPreApplyAdapter.readString(b, "custName")),
                Money.of(new BigDecimal(ChannelPreApplyAdapter.readString(b, "amountInWan"))
                        .multiply(new BigDecimal("10000")), "CNY"),
                DateRange.of(LocalDate.parse(ChannelPreApplyAdapter.readString(b, "startDate"), DATE),
                        LocalDate.parse(ChannelPreApplyAdapter.readString(b, "endDate"), DATE)),
                ChannelPreApplyAdapter.readString(b, "guaranteeType"), splitAttachments(b),
                ChannelPreApplyAdapter.readString(b, "signingElementNo"),
                new HashMap<>());
    }

    /**
     * 附件格式："fileName|fileUrl;fileName|fileUrl"，归一为 Attachment 值对象列表。
     * <p>
     * 管道符按 limit 2 分割（URL 含 "|" 时保留余段）；畸形段（缺 "|"）**报错而非静默丢弃**，
     * 避免渠道侧附件被悄悄吞掉。注意：文件名/URL 本身不得含 ";"（分隔符无转义规则）。
     */
    private List<Attachment> splitAttachments(Map<String, Object> b) {
        List<Attachment> list = new ArrayList<>();
        String v = ChannelPreApplyAdapter.readString(b, "attachments");
        if (v != null && !v.trim().isEmpty()) {
            for (String item : v.split(";")) {
                String[] pair = item.split("\\|", 2);
                if (pair.length != 2 || pair[0].trim().isEmpty() || pair[1].trim().isEmpty()) {
                    throw new BusinessException(ErrorCode.INVALID_PARAM,
                            "CHANNEL_D 附件格式非法（应为 fileName|fileUrl）：" + item);
                }
                list.add(new Attachment(pair[0].trim(), pair[1].trim()));
            }
        }
        return list;
    }
}
