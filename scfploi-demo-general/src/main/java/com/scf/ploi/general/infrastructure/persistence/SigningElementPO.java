package com.scf.ploi.general.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 签约要素持久化对象（t_signing_element，general 共享上下文，保函/票据共用）。
 */
@Data
@TableName("t_signing_element")
public class SigningElementPO {

    /** 签约要素号即主键 */
    @TableId(value = "signing_element_no", type = IdType.INPUT)
    private String signingElementNo;
    private String customerNo;
    private String customerName;
    /** 签约机构 */
    private String orgNo;
    /** 签约主体 */
    private String subjectNo;
    /** 关联额度 */
    private java.math.BigDecimal creditLimit;
    /** 合同实例号（合同中心选择模板后回填） */
    private String contractInstanceNo;
    private String status;
}
