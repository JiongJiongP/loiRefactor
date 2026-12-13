package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 详情页"基本信息"区块：聚合字段直查（读模型，不加载聚合）。
 */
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
