package com.scf.ploi.demo.application.preapply.command;

import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/** 由 {@link StandardPreApplyCommandFactory} 统一组装，只保留标准化申请数据，查询结果由上下文承载。 */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class StandardPreApplyCommand {

    /** 接入方编码，与渠道申请 ID 共同标识一笔申请。 */
    String channelCode;
    /** 渠道申请 ID，作为该渠道内的业务流水号。 */
    String channelBizNo;
    /** 接入方发起本次推送的时间。 */
    OffsetDateTime applicationTime;
    /** 本次申请提交的客户号和名称，演示环境不查询真实客户资料。 */
    CustomerInfo customer;
    /** 已按主货币单位换算并校验精度的保函金额。 */
    Money amount;
    /** 经领域规则校验的保函期限。 */
    DateRange period;
    /** 保函品种。 */
    String guaranteeType;
    /** 已校验文件 ID 与下载校验码的附件清单。 */
    List<Attachment> attachments;
    /** 关联的签约要素号。 */
    String signingElementNo;
    /** 供渠道处理器消费的增量字段，例如 C 渠道的 tradeMode。 */
    Map<String, Object> extra;
}
