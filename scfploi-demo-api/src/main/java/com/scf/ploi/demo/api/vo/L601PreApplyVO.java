package com.scf.ploi.demo.api.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/** L601 三方保函开立申请请求。所有接入方共用此报文结构。 */
@Getter
@Setter
public class L601PreApplyVO {

    /** 渠道编码，用于选择字段解释规则和区分幂等范围。 */
    private String channelCode;

    /** 接入方的申请 ID，与渠道编码组成幂等键。 */
    private String applicationId;

    /** 接入方发起本次申请的时间，JSON 使用带时区偏移的 ISO-8601 格式。 */
    private OffsetDateTime applicationTime;

    /** 申请客户号。 */
    private String customerNo;

    /** 申请客户名称。 */
    private String customerName;

    /** 保函金额，字段单位由渠道的接入约定确定。 */
    private BigDecimal amount;

    /** 币种代码，例如 CNY。 */
    private String currency;

    /** 保函起始日。 */
    private LocalDate startDate;

    /** 保函到期日。 */
    private LocalDate endDate;

    /** 保函品种。 */
    private String guaranteeType;

    /** 关联的签约要素号。 */
    private String signingElementNo;

    /** 申请附件清单，可以省略。 */
    private List<AttachmentVO> attachments;

    /** 渠道增量字段，由对应渠道插件按需解释。 */
    private Map<String, Object> extensions;

    /** L601 接入方文件服务的附件引用。 */
    @Getter
    @Setter
    public static class AttachmentVO {

        /** 文件服务分配的文件 ID。 */
        private String fileId;

        /** 文件下载时由文件服务核验的校验码。 */
        private String downloadVerificationCode;
    }
}
