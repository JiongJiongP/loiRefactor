package com.scf.ploi.demo.domain.loi.model;

import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import lombok.Value;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 开立申请号值对象。应用服务对外用 String，内部经 of() 转换。
 */
@Value
public class LoiApplyId {

    String value;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public static LoiApplyId next() {
        String rand = String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
        return new LoiApplyId("LOI" + LocalDateTime.now().format(FMT) + rand);
    }

    public static LoiApplyId of(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "申请号不能为空");
        }
        return new LoiApplyId(value);
    }

    public String getValue() {
        return value;
    }
}
