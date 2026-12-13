package com.scf.ploi.general.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 保证金账户持久化对象（t_margin_account，general 共享上下文）。
 * 状态机：PREOPENED（网银预开）→ OPENED（受理时账户中台开户）→ DEPOSITED（入金完成）。
 */
@Data
@TableName("t_margin_account")
public class MarginAccountPO {

    /** 账号即主键（网银预开、随正式报文传入） */
    @TableId(value = "account_no", type = IdType.INPUT)
    private String accountNo;
    private String customerName;
    private String status;
    /** 入金成功后回填 */
    private BigDecimal depositAmount;
    private String currency;
}
