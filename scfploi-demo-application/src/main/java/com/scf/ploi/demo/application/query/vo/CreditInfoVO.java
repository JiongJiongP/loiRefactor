package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

@Data
public class CreditInfoVO {

    private String creditUse;
    private String repaymentSource;
    private String remark;
    private boolean confirmed;
}
