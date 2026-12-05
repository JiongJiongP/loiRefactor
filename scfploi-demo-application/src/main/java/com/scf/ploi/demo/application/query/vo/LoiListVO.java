package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class LoiListVO {

    private String applyNo;
    private String status;
    private String customerName;
    private BigDecimal amount;
    private LocalDateTime createTime;
}
