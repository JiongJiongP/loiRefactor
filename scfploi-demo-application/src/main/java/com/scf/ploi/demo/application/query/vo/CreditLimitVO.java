package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 详情页"关联额度"区块：来自签约要素（general 应用服务查询）。
 */
@Data
public class CreditLimitVO {

    private String signingElementNo;
    private BigDecimal creditLimit;
}
