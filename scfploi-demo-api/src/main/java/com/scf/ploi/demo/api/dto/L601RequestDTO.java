package com.scf.ploi.demo.api.dto;

import lombok.Data;

import java.util.Map;

/**
 * L601 三方渠道预申请入站报文信封。
 * body 为渠道原始字段（各渠道格式不同），由前置层渠道适配器解析。
 */
@Data
public class L601RequestDTO {

    /** 接入方编码（CHANNEL_A / CHANNEL_B / CHANNEL_C） */
    private String channelCode;

    /** 渠道业务流水号（幂等键：channelCode + channelBizNo） */
    private String channelBizNo;

    /** 渠道原始报文字段 */
    private Map<String, Object> body;
}
