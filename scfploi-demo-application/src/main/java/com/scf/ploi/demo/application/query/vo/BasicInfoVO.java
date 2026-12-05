package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class BasicInfoVO {

    private String applyNo;
    private String status;
    private String customerNo;
    private String customerName;
    private BigDecimal amount;
    private String currency;
    private LocalDate startDate;
    private LocalDate endDate;
    private String guaranteeType;
    private String channel;
    private String remark;
}
