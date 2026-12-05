package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.util.List;

/**
 * 审批流节点图 + 审核意见信息（来自审批流系统 queryFlow）。
 */
@Data
public class ApprovalInfoVO {

    private String flowId;
    private List<ApprovalNodeVO> nodes;

    @Data
    public static class ApprovalNodeVO {
        private String postName;
        private String status;
        private String opinion;
        private String operatedBy;
    }
}
