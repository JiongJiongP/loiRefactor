package com.scf.ploi.general.domain;

import lombok.Getter;

/**
 * general 上下文的业务异常（guard 失败抛出，不改变任何状态）。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final String code;

    public BusinessException(ErrorCode code, String message) {
        super(message);
        this.code = code.name();
    }
}
