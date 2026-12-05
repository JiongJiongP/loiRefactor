package com.scf.ploi.general.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("t_margin_account")
public class MarginAccountPO {

    @TableId(value = "account_no", type = IdType.INPUT)
    private String accountNo;
    private String customerName;
    private String status;
    private BigDecimal depositAmount;
    private String currency;
}
