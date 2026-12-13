package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

/**
 * 三方预申请列表项（预申请管理页，读模型直查）。
 */
@Data
public class PreApplyListVO {

    private String preApplyNo;
    private String channelCode;
    private String channelBizNo;
    private String customerName;
    private String status;
}
