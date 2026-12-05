package com.scf.ploi.demo.domain.loi.model;

/**
 * 来源渠道：网银（直客/三方客户走网银签约）、直连渠道（跳过网银）、三方渠道 A/B/C（预申请）。
 */
public enum Channel {

    EBANK,
    CHANNEL_A,
    CHANNEL_B,
    CHANNEL_C,
    DIRECT
}
