package com.scf.ploi.demo.domain.loi.model;

import lombok.Value;

/**
 * 补充信贷信息值对象（详情页手工录入，用于后续生成主合同的要素）。
 */
@Value
public class SupplementaryCreditInfo {

    String creditUse;
    String repaymentSource;
    String remark;
}
