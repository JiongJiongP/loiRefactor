package com.scf.ploi.demo.domain.loi.model;

import lombok.Value;

import java.util.List;

/**
 * 审批流信息（详情页"审批流节点图"与"审核意见信息"页签的数据来源）。
 */
@Value
public class ApprovalFlowInfo {

    String flowId;
    List<ApprovalNode> nodes;

    @Value
    public static class ApprovalNode {

        String postName;
        NodeStatus status;
        String opinion;
        String operatedBy;

        public enum NodeStatus {
            PENDING,
            PASSED
        }
    }
}
