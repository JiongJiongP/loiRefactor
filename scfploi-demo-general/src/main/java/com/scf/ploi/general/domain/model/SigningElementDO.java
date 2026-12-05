package com.scf.ploi.general.domain.model;

import lombok.Getter;

import java.math.BigDecimal;

/**
 * 签约要素聚合（签约公共上下文）。
 * 所有权归 general：保函与票据共用，只经 {@link com.scf.ploi.general.application.SigningElementAppService} 访问。
 */
@Getter
public class SigningElementDO {

    private String signingElementNo;
    private String customerNo;
    private String customerName;
    /** 签约机构 */
    private String orgNo;
    /** 签约主体 */
    private String subjectNo;
    /** 关联额度 */
    private BigDecimal creditLimit;
    /** 合同实例号（合同中心选择模板后回填） */
    private String contractInstanceNo;
    private SigningElementStatus status;

    public static SigningElementDO create(String no, String customerNo, String customerName,
                                          String orgNo, String subjectNo,
                                          BigDecimal creditLimit, String contractInstanceNo) {
        SigningElementDO e = new SigningElementDO();
        e.signingElementNo = no;
        e.customerNo = customerNo;
        e.customerName = customerName;
        e.orgNo = orgNo;
        e.subjectNo = subjectNo;
        e.creditLimit = creditLimit;
        e.contractInstanceNo = contractInstanceNo;
        e.status = SigningElementStatus.ACTIVE;
        return e;
    }
}
