package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreditLimitVO {

    private String signingElementNo;
    private BigDecimal creditLimit;
}
