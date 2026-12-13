package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 开立管理页列表项：mapper 直查的列表投影（读模型）。
 */
@Data
public class LoiListVO {

    private String applyNo;
    private String status;
    private String customerName;
    private BigDecimal amount;
    private LocalDateTime createTime;
}
