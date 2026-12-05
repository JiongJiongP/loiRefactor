package com.scf.ploi.demo.api.dto;

import lombok.Data;

/**
 * 详情页"补充信贷信息"页签保存请求（已受理状态内的普通动作，不迁状态）。
 */
@Data
public class ConfirmCreditInfoRequestDTO {

    private String creditUse;

    private String repaymentSource;

    private String remark;

    private String operatorId;

    private String operatorName;
}
