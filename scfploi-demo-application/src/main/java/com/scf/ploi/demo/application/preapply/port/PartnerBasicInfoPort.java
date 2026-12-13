package com.scf.ploi.demo.application.preapply.port;

import com.scf.ploi.demo.application.preapply.context.PartnerBasicInfo;

/** 渠道 B 基本信息查询端口，隔离外部系统的报文和通信协议。 */
public interface PartnerBasicInfoPort {

    /** 按接入方侧客户号查询本次申请所需的基本资料。 */
    PartnerBasicInfo queryBasicInfo(String partnerCustomerNo);
}
