package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

/**
 * 关联担保信息（演示假设：取签约要素的签约主体/机构，设计文档 §15 假设 3）。
 */
@Data
public class GuarantyVO {

    private String orgNo;
    private String subjectNo;
}
