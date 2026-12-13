package com.scf.ploi.demo.domain.preapply.model;

import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import lombok.Value;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 预申请号值对象。
 */
@Value
public class PreApplyId {

    String value;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 生成新预申请号：PRE+时间戳+3 位随机数（DEMO 简化，生产替换为序列服务/发号器）。 */
    public static PreApplyId next() {
        String rand = String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
        return new PreApplyId("PRE" + LocalDateTime.now().format(FMT) + rand);
    }

    public static PreApplyId of(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "预申请号不能为空");
        }
        return new PreApplyId(value);
    }

    public String getValue() {
        return value;
    }
}
