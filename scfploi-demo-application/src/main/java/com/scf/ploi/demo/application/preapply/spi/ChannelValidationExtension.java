package com.scf.ploi.demo.application.preapply.spi;

import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;

/** 在公共字段校验后追加接入方约束，未注册的渠道直接继续。 */
public interface ChannelValidationExtension extends PreApplyExtension {

    /** 只检查报文字段，校验失败时阻止后续查询和下载。 */
    void validate(PreApplyCommand input);
}
