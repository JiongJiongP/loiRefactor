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

    /** 保函上下文领域异常：状态机 guard 失败/业务规则不满足（状态不动）。 */
    @ExceptionHandler(BusinessException.class)
    public ApiResponse<Void> business(BusinessException e) {
        return ApiResponse.error(ErrorCode.BUSINESS_ERROR, e.getCode() + "：" + e.getMessage());
    }

    /** general 共享上下文领域异常（未在用例内翻译时的兜底，错误码带 general 前缀语义）。 */
    @ExceptionHandler(com.scf.ploi.general.domain.BusinessException.class)
    public ApiResponse<Void> generalBusiness(com.scf.ploi.general.domain.BusinessException e) {
        return ApiResponse.error(ErrorCode.BUSINESS_ERROR, e.getCode() + "：" + e.getMessage());
    }

    /**
     * 报文不可读（JSON 解析失败/字段类型不符）→ HTTP 400：
     * 系统间回调（如审批流回执）必须凭非 2xx 状态触发重试，不能把坏报文当成功确认。
     */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> unreadable(org.springframework.http.converter.HttpMessageNotReadableException e) {
        return ApiResponse.error(ErrorCode.BAD_REQUEST, "报文解析失败：" + e.getMessage());
    }

    /**
     * 未预期异常 → HTTP 500：同样保证回调方按状态码重试；
     * 业务错误（BusinessException）保持 200 + 业务信封（前端演示约定）。
     */
    @ExceptionHandler(Exception.class)
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> unknown(Exception e) {
        log.error("未预期异常", e);
        return ApiResponse.error(ErrorCode.BUSINESS_ERROR, "系统异常：" + e.getMessage());
    }
}
