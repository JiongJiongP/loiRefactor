package com.scf.ploi.general.application;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 签约要素信息读模型（详情页"关联额度/关联担保信息"区块的数据来源）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SigningElementInfoVO {

    private String signingElementNo;
    private String orgNo;
    private String subjectNo;
    private BigDecimal creditLimit;
    private String contractInstanceNo;
}
