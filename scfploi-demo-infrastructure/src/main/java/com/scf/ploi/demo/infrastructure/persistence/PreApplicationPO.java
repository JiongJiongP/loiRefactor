package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 三方预申请持久化对象（t_pre_application）。
 * 字段含义与聚合一一对应，见 {@link com.scf.ploi.demo.domain.preapply.model.PreApplicationDO}。
 */
@Data
@TableName("t_pre_application")
public class PreApplicationPO {

    /** 业务号即主键（PreApplyId），业务号做主键必须显式 INPUT，否则 MP 不注入 selectById */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;
    /** 幂等键之一：接入方编码（与 channel_biz_no 建库级唯一索引 uk_channel_biz） */
    private String channelCode;
    /** 幂等键之二：渠道业务流水号 */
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
    /** 被哪笔正式申请使用（标记已使用时回填） */
    private String usedByApplyNo;
    /** 背景审核驳回原因（重推时清空） */
    private String reviewReason;
}
