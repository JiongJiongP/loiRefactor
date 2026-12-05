package com.scf.ploi.general.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("t_signing_element")
public class SigningElementPO {

    private String signingElementNo;
    private String customerNo;
    private String customerName;
    private String orgNo;
    private String subjectNo;
    private java.math.BigDecimal creditLimit;
    private String contractInstanceNo;
    private String status;
}
