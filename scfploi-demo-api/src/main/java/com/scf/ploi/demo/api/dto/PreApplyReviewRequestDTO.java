package com.scf.ploi.demo.api.dto;

import lombok.Data;

/**
 * 客户经理背景审核请求（通过/驳回）。
 */
@Data
public class PreApplyReviewRequestDTO {

    private String operatorId;

    private String operatorName;

    /** true=通过；false=驳回 */
    private boolean pass;

    /** 驳回原因（驳回时必填） */
    private String reason;
}
