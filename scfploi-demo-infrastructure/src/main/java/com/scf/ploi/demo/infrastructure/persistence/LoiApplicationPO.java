package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 开立申请持久化对象（值对象平铺列）。
 */
@Data
@TableName("t_loi_application")
public class LoiApplicationPO {

    @TableId(type = IdType.AUTO)
    private Long id;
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
    private String signingElementNo;
    private String marginAccountNo;
    private String preApplyNo;
    private String masterContractNo;
    private Integer approvalRound;
    private String approvalFlowId;
    private String jobRequestId;
    private Boolean jobSubmitted;
    private String remark;
    private String creditUse;
    private String repaymentSource;
    private String creditRemark;
    private Boolean creditConfirmed;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
