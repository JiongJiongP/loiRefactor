package com.scf.ploi.demo.api.dto;

import lombok.Data;

/**
 * 正式开立申请入站报文（网银回调 / 直连渠道）。
 * 字段以正式报文为准；preApplyNo 非空时校验客户一致并将预申请标记已使用。
 */
@Data
public class SubmitLoiApplicationRequestDTO {

    private String customerNo;

    private String customerName;

    private String amount;

    private String currency;

    /** yyyy-MM-dd */
    private String startDate;

    /** yyyy-MM-dd */
    private String endDate;

    private String guaranteeType;

    /** EBANK / DIRECT */
    private String channel;

    private String signingElementNo;

    /** 网银签约时由网银预开的保证金账号 */
    private String marginAccountNo;

    /** 三方渠道预申请号（网银版直客为空） */
    private String preApplyNo;
}
