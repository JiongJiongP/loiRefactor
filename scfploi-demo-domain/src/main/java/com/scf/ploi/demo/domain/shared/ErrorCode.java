package com.scf.ploi.demo.domain.shared;

/**
 * 保函开立上下文的领域错误码。
 */
public enum ErrorCode {

    ILLEGAL_STATE,
    DUPLICATE_PUSH,
    RISK_FAILED,
    MARGIN_FAILED,
    CUSTOMER_MISMATCH,
    SIGNING_ELEMENT_MISSING,
    DATA_NOT_FOUND,
    CORE_BOOK_FAILED,
    CHANNEL_UNSUPPORTED,
    TRADE_MODE_REQUIRED
}
