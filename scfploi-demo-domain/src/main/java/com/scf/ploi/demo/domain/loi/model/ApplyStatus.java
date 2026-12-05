package com.scf.ploi.demo.domain.loi.model;

/**
 * 开立申请状态机（设计文档附录 A.2）。
 * 主链：SUBMITTED → ACCEPTED → IN_APPROVAL → APPROVED → MC_GENERATING → MC_READY → ISSUED；
 * 失败/退回/回滚分支见迁移表。
 */
public enum ApplyStatus {

    /** 已提交至银行（网银/直连正式申请入站） */
    SUBMITTED,
    /** 已受理（风控通过 + 保证金开户入金成功） */
    ACCEPTED,
    /** 审批中（四岗进度由审批流系统管理） */
    IN_APPROVAL,
    /** 已审批（待发送作业） */
    APPROVED,
    /** 主合同生成中（已发作业系统） */
    MC_GENERATING,
    /** 待下柜开立（主合同已生成） */
    MC_READY,
    /** 已开立（终态） */
    ISSUED,
    /** 主合同生成失败（可重发/可审核回滚） */
    MC_FAILED,
    /** 已退回客户（终态：退回网银，客户只能新发一笔） */
    RETURNED_TO_CUSTOMER
}
