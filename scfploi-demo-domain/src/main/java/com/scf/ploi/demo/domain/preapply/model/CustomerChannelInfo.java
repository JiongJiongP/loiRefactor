package com.scf.ploi.demo.domain.preapply.model;

import lombok.Value;

/** 客户在指定接入方的关联身份，供渠道补充申请资料时使用。 */
@Value
public class CustomerChannelInfo {

    /** 关联关系所属的接入方。 */
    String channelCode;
    /** 接入方系统识别客户使用的编号。 */
    String partnerCustomerNo;
}
