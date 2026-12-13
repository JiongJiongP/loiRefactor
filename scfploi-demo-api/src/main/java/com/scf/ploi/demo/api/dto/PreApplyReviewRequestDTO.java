package com.scf.ploi.demo.api.dto;

import lombok.Data;

/**
 * 客户经理背景审核请求（通过/驳回）。
 */
@Data
public class PreApplyReviewRequestDTO {

    private String operatorId;

    private String operatorName;

    /**
     * true=通过；false=驳回；null=未传（校验拦截）。
     * 用包装类型：基本类型缺省 false，报文漏传会被静默当作"驳回"执行。
     */
    private Boolean pass;

    /** 驳回原因（驳回时必填） */
    private String reason;
}
