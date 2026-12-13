package com.scf.ploi.demo.domain.preapply.model;

import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import lombok.Getter;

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
    private CustomerInfo customer;
    private Money amount;
    private DateRange period;
    private String guaranteeType;
    private List<Attachment> attachments;
    private String signingElementNo;
    private PreApplyStatus status;
    private String usedByApplyNo;
    private String reviewReason;

    public static PreApplicationDO apply(PreApplyId id, String channelCode, String channelBizNo,
                                         CustomerInfo customer, Money amount, DateRange period,
                                         String guaranteeType, List<Attachment> attachments,
                                         String signingElementNo) {
        PreApplicationDO p = new PreApplicationDO();
        p.id = id;
        p.channelCode = channelCode;
        p.channelBizNo = channelBizNo;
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

    /** 已退回的预申请可沿用原编号重推，清除驳回原因后回到待确认。 */
    public void repush(CustomerInfo customer, Money amount, DateRange period,
                       String guaranteeType, List<Attachment> attachments, String signingElementNo) {
        // 待确认的重复推送使用专用错误码，已确认和已使用返回非法状态。
        if (status == PreApplyStatus.PENDING_CONFIRM) {
            throw new BusinessException(ErrorCode.DUPLICATE_PUSH, "待确认状态重复推送：" + channelBizNo);
        }
        guard(status == PreApplyStatus.RETURNED, "已确认/已使用不允许重推：" + channelBizNo);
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

    /** 仓储回灌（恢复路径）。 */
    public static PreApplicationDO rehydrate(String id, String channelCode, String channelBizNo,
                                             String customerNo, String customerName, String amount,
                                             String currency, java.time.LocalDate start, java.time.LocalDate end,
                                             String guaranteeType, List<Attachment> attachments,
                                             String signingElementNo, String status, String usedByApplyNo,
                                             String reviewReason) {
        PreApplicationDO p = new PreApplicationDO();
        p.id = PreApplyId.of(id);
        p.channelCode = channelCode;
        p.channelBizNo = channelBizNo;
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
