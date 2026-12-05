package com.scf.ploi.demo.api.dto;

import lombok.Data;

/**
 * 审核回滚请求（已审批/主合同生成失败/待下柜开立 → 已受理）。
 */
@Data
public class RollbackRequestDTO {

    private String operatorId;

    private String operatorName;

    private String remark;
}
