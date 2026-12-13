package com.scf.ploi.demo.domain.preapply.model;

import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 三方预申请聚合。
 * 状态机（设计文档附录 A.1）：
 * 待确认 → 已确认 → 已使用；驳回 → 已退回 →（渠道重推）待确认；
 * 已确认/已使用/待确认重推均报错（待确认重推视为重复推送）。
 */
@Getter
public class PreApplicationDO {

    private PreApplyId id;
    private String channelCode;
    private String channelBizNo;
    /** 接入方申请时间，历史记录可以没有该字段。 */
    private OffsetDateTime applicationTime;
    private CustomerInfo customer;
    private Money amount;
    private DateRange period;
    private String guaranteeType;
    private List<Attachment> attachments;
    private String signingElementNo;
    private PreApplyStatus status;
    private String usedByApplyNo;
    private String reviewReason;

    /** 创建没有接入方申请时间的兼容记录。 */
    public static PreApplicationDO apply(PreApplyId id, String channelCode, String channelBizNo,
                                         CustomerInfo customer, Money amount, DateRange period,
                                         String guaranteeType, List<Attachment> attachments,
                                         String signingElementNo) {
        return apply(id, channelCode, channelBizNo, customer, amount, period, guaranteeType,
                attachments, signingElementNo, null);
    }

    /** 首次接收申请，保存接入方申请时间并进入待确认。 */
    public static PreApplicationDO apply(PreApplyId id, String channelCode, String channelBizNo,
                                         CustomerInfo customer, Money amount, DateRange period,
                                         String guaranteeType, List<Attachment> attachments,
                                         String signingElementNo, OffsetDateTime applicationTime) {
        PreApplicationDO p = new PreApplicationDO();
        p.id = id;
        p.channelCode = channelCode;
        p.channelBizNo = channelBizNo;
        p.applicationTime = applicationTime;
        p.customer = customer;
        p.amount = amount;
        p.period = period;
        p.guaranteeType = guaranteeType;
        p.attachments = attachments == null ? new ArrayList<>() : new ArrayList<>(attachments);
        p.signingElementNo = signingElementNo;
        p.status = PreApplyStatus.PENDING_CONFIRM;
        return p;
    }

    public void reviewPassed(Operator op) {
        guard(status == PreApplyStatus.PENDING_CONFIRM, "仅待确认状态可背景审核通过");
        this.status = PreApplyStatus.CONFIRMED;
    }

    public void reviewRejected(Operator op, String reason) {
        guard(status == PreApplyStatus.PENDING_CONFIRM, "仅待确认状态可背景审核驳回");
        this.reviewReason = reason;
        this.status = PreApplyStatus.RETURNED;
    }

    /** 兼容未提供新申请时间的重推调用，沿用原申请时间。 */
    public void repush(CustomerInfo customer, Money amount, DateRange period,
                       String guaranteeType, List<Attachment> attachments, String signingElementNo) {
        repush(customer, amount, period, guaranteeType, attachments, signingElementNo, applicationTime);
    }

    /** 已退回的预申请沿用原编号重推，替换本次申请资料和时间，再回到待确认。 */
    public void repush(CustomerInfo customer, Money amount, DateRange period,
                       String guaranteeType, List<Attachment> attachments, String signingElementNo,
                       OffsetDateTime applicationTime) {
        // 待确认的重复推送使用专用错误码，已确认和已使用返回非法状态。
        if (status == PreApplyStatus.PENDING_CONFIRM) {
            throw new BusinessException(ErrorCode.DUPLICATE_PUSH, "待确认状态重复推送：" + channelBizNo);
        }
        guard(status == PreApplyStatus.RETURNED, "已确认/已使用不允许重推：" + channelBizNo);
        this.applicationTime = applicationTime;
        this.customer = customer;
        this.amount = amount;
        this.period = period;
        this.guaranteeType = guaranteeType;
        this.attachments = attachments == null ? new ArrayList<>() : new ArrayList<>(attachments);
        this.signingElementNo = signingElementNo;
        this.reviewReason = null;
        this.status = PreApplyStatus.PENDING_CONFIRM;
    }

    public void markUsed(String applyNo) {
        guard(status == PreApplyStatus.CONFIRMED, "仅已确认状态可被正式申请使用");
        this.usedByApplyNo = applyNo;
        this.status = PreApplyStatus.USED;
    }

    /** 仓储回灌，申请时间允许为空以兼容增加该字段之前的记录。 */
    public static PreApplicationDO rehydrate(String id, String channelCode, String channelBizNo,
                                             String customerNo, String customerName, String amount,
                                             String currency, java.time.LocalDate start, java.time.LocalDate end,
                                             String guaranteeType, List<Attachment> attachments,
                                             String signingElementNo, String status, String usedByApplyNo,
                                             String reviewReason, OffsetDateTime applicationTime) {
        PreApplicationDO p = new PreApplicationDO();
        p.id = PreApplyId.of(id);
        p.channelCode = channelCode;
        p.channelBizNo = channelBizNo;
        p.applicationTime = applicationTime;
        p.customer = new CustomerInfo(customerNo, customerName);
        p.amount = Money.of(amount, currency);
        p.period = DateRange.of(start, end);
        p.guaranteeType = guaranteeType;
        p.attachments = attachments == null ? new ArrayList<>() : new ArrayList<>(attachments);
        p.signingElementNo = signingElementNo;
        p.status = PreApplyStatus.valueOf(status);
        p.usedByApplyNo = usedByApplyNo;
        p.reviewReason = reviewReason;
        return p;
    }

    private void guard(boolean ok, String message) {
        if (!ok) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, message);
        }
    }
}
