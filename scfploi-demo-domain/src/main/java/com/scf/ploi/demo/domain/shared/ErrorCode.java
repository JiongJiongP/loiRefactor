package com.scf.ploi.demo.domain.shared;

/**
 * 保函开立上下文的领域错误码。
 */
public enum ErrorCode {

    /** 状态机 guard 失败 / 业务规则不满足（状态不动） */
    ILLEGAL_STATE,
    /** 入参校验失败（必填缺失、格式/精度不合法） */
    INVALID_PARAM,
    DUPLICATE_PUSH,
    RISK_FAILED,
    MARGIN_FAILED,
    /** 客户系统已确认预申请中的客户号不存在。 */
    CUSTOMER_NOT_FOUND,
    CUSTOMER_MISMATCH,
    SIGNING_ELEMENT_MISSING,
    DATA_NOT_FOUND,
    CORE_BOOK_FAILED,
    CHANNEL_UNSUPPORTED,
    TRADE_MODE_REQUIRED
}
