package com.scf.ploi.demo.application.preapply.spi;

import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;

/** 替换报文客户号的取值方式，默认直接使用 customerNo。 */
public interface CustomerIdentityExtension extends PreApplyExtension {

    /** 解析银行客户号，结果仍须通过公共格式和存在性校验。 */
    String resolveCustomerNo(PreApplyCommand input);
}
