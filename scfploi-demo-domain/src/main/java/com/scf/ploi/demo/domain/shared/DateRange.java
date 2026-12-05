package com.scf.ploi.demo.domain.shared;

import lombok.Value;

import java.time.LocalDate;

/**
 * 期限值对象（起止日）。
 */
@Value
public class DateRange {

    LocalDate start;
    LocalDate end;

    public static DateRange of(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "起止日不能为空");
        }
        if (start.isAfter(end)) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "起始日不能晚于到期日");
        }
        return new DateRange(start, end);
    }
}
