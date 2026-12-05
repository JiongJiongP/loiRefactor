package com.scf.ploi.general.application;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 合同中心查询签约主体/机构的读模型（防腐层入站演示）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SigningPartiesVO {

    private String signingElementNo;
    private String orgNo;
    private String subjectNo;
    private String contractInstanceNo;
}
