package com.scf.ploi.general.domain;

/**
 * general 上下文内的领域错误码（独立于 ploi domain 的错误码）。
 */
public enum ErrorCode {

    /** 入参校验失败（必填缺失、金额/币种不合法） */
    INVALID_PARAM,
    DUPLICATE_SIGNING_ELEMENT,
    SIGNING_ELEMENT_NOT_FOUND,
    MARGIN_STATE_ILLEGAL,
    MARGIN_DEPOSIT_FAILED
}
