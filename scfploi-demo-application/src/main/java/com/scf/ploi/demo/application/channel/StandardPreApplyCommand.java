package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import lombok.Value;

import java.util.List;
import java.util.Map;

/**
 * 标准保函三方开立申请报文——前置层吸收渠道差异后的统一形态，标准层只认识它。
 * extra 供渠道适配器携带个性化字段（如 C 渠道的 tradeMode），由编排层扩展点消费。
 */
@Value
public class StandardPreApplyCommand {

    String channelCode;
    String channelBizNo;
    CustomerInfo customer;
    Money amount;
    DateRange period;
    String guaranteeType;
    List<Attachment> attachments;
    String signingElementNo;
    Map<String, Object> extra;
}
