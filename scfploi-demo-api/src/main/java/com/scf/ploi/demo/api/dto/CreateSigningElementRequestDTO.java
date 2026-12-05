package com.scf.ploi.demo.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 新增签约要素请求（签约要素维护菜单）。
 */
@Data
public class CreateSigningElementRequestDTO {

    private String signingElementNo;
    private String customerNo;
    private String customerName;
    /** 签约机构 */
    private String orgNo;
    /** 签约主体 */
    private String subjectNo;
    /** 关联额度 */
    private BigDecimal creditLimit;
    /** 合同实例号（合同中心选择模板后回填） */
    private String contractInstanceNo;
}
