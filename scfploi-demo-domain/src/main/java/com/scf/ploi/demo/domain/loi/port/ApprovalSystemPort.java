package com.scf.ploi.demo.domain.loi.port;

import com.scf.ploi.demo.domain.loi.model.ApprovalFlowInfo;

/**
 * 审批流系统（行内自有）防腐层端口：创建流程 + 详情页节点/意见查询。
 */
public interface ApprovalSystemPort {

    /** 创建审批流程，返回流程实例号。幂等键：applyNo + round。 */
    String startFlow(String applyNo, int round);

    ApprovalFlowInfo queryFlow(String applyNo, String flowId);
}
