package com.scf.ploi.demo.application.preapply.command;

import lombok.Builder;
import lombok.Singular;
import lombok.ToString;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/** 预申请用例入参。字段使用接入方提交的单位，由应用层按渠道解释。 */
@Value
@Builder
public class PreApplyCommand {

    /** 接入方编码，决定字段语义和幂等范围。 */
    String channelCode;
    /** 接入方申请 ID，重推时沿用原流水号。 */
    String channelBizNo;
    /** 本次申请的发起时间。 */
    OffsetDateTime applicationTime;
    /** 申请客户号。 */
    String customerNo;
    /** 申请客户名。 */
    String customerName;
    /** 渠道原始金额，尚未换算为主货币单位。 */
    BigDecimal amount;
    /** 保函币种。 */
    String currency;
    /** 保函起始日。 */
    LocalDate startDate;
    /** 保函到期日。 */
    LocalDate endDate;
    /** 保函品种。 */
    String guaranteeType;
    /** 关联的签约要素号。 */
    String signingElementNo;
    /** 文件引用清单，未提交时为空。 */
    @Singular
    List<FileReference> attachments;
    /** 渠道增量字段，缺省时为只读空映射。 */
    @Singular(ignoreNullCollections = true)
    Map<String, Object> extensions;

    /** 申请附件在接入方文件服务中的引用。 */
    @Value
    public static class FileReference {
        /** 接入方分配的文件 ID。 */
        String fileId;
        /** 配套下载校验码，排除在命令的文本表示之外。 */
        @ToString.Exclude
        String downloadVerificationCode;
    }
}
