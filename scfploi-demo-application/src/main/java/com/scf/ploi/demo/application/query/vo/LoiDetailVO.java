package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.util.List;

/**
 * 开立详情读模型（8 个页签区块 + 主合同区块，设计文档 §12）：
 * 基本信息 / 关联额度 / 关联担保信息 / 风控结果 / 流水信息 / 补充信贷信息 / 审批流节点图 / 审核意见信息。
 * 查询走 mapper 直查与外部系统查询，不加载聚合。
 */
@Data
public class LoiDetailVO {

    private BasicInfoVO basic;
    private CreditLimitVO creditLimit;
    private GuarantyVO guaranty;
    private RiskResultVO riskResult;
    private List<FlowItemVO> flows;
    private CreditInfoVO creditInfo;
    private ApprovalInfoVO approval;
    private MasterContractVO masterContract;
}
