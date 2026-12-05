package com.scf.ploi.demo.domain.loi.model;

import lombok.Value;

/**
 * 保证金账户引用（另一个上下文的聚合，只存账号；网银预开、随正式报文传入）。
 */
@Value
public class MarginAccountRef {

    String accountNo;
}
