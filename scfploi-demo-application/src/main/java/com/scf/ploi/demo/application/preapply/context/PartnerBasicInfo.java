package com.scf.ploi.demo.application.preapply.context;

import lombok.Value;

/** 接入方根据关联客户号补充的申请资料，仅在本次用例中使用。 */
@Value
public class PartnerBasicInfo {

    /** 接入方侧的客户标识。 */
    String partnerCustomerNo;
    /** 接入方返回的项目名称。 */
    String projectName;
}
