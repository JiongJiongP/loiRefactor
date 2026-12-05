package com.scf.ploi.demo.domain.shared;

import lombok.Getter;

/**
 * 领域业务异常：状态机 guard 失败 / 业务规则不满足时抛出，**不产生任何状态变化**。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final String code;

    public BusinessException(ErrorCode code, String message) {
        super(message);
        this.code = code.name();
    }
}
