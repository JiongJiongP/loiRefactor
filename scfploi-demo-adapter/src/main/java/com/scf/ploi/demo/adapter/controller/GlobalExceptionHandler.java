package com.scf.ploi.demo.adapter.controller;

import com.scf.ploi.demo.adapter.aop.ForbiddenException;
import com.scf.ploi.demo.api.common.ApiResponse;
import com.scf.ploi.demo.api.common.ErrorCode;
import com.scf.ploi.demo.domain.shared.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 统一异常转响应：领域业务异常 → BUSINESS_ERROR；角色不足 → FORBIDDEN。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ForbiddenException.class)
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.FORBIDDEN)
    public ApiResponse<Void> forbidden(ForbiddenException e) {
        return ApiResponse.error(ErrorCode.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(BusinessException.class)
    public ApiResponse<Void> business(BusinessException e) {
        return ApiResponse.error(ErrorCode.BUSINESS_ERROR, e.getCode() + "：" + e.getMessage());
    }

    @ExceptionHandler(com.scf.ploi.general.domain.BusinessException.class)
    public ApiResponse<Void> generalBusiness(com.scf.ploi.general.domain.BusinessException e) {
        return ApiResponse.error(ErrorCode.BUSINESS_ERROR, e.getCode() + "：" + e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> unknown(Exception e) {
        log.error("未预期异常", e);
        return ApiResponse.error(ErrorCode.BUSINESS_ERROR, "系统异常：" + e.getMessage());
    }
}
