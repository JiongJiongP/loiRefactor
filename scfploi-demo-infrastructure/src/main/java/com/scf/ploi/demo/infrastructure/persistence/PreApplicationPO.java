package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@TableName("t_pre_application")
public class PreApplicationPO {

    /** 业务号即主键（PreApplyId） */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;
    private String channelCode;
    private String channelBizNo;
    private String customerNo;
    private String customerName;
    private BigDecimal amount;
    private String currency;
    private LocalDate startDate;
    private LocalDate endDate;
    private String guaranteeType;
    /** 附件序列化：逗号分隔的 fileName|fileUrl */
    private String attachments;
    private String signingElementNo;
    private String status;
    private String usedByApplyNo;
    private String reviewReason;
}
