package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

/**
 * 详情页"补充信贷信息"区块：详情确认动作回填的三要素 + 确认标记。
 */
@Data
public class CreditInfoVO {

    private String creditUse;
    private String repaymentSource;
    private String remark;
    /** 是否已确认（发起审批的前置 guard） */
    private boolean confirmed;
}
