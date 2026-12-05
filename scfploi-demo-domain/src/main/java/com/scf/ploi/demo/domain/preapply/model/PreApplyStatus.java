package com.scf.ploi.demo.domain.preapply.model;

/**
 * 三方预申请状态（业务确认）：
 * 待确认 → 已确认（背景审核通过，网银可见）→ 已使用（正式申请到达）；
 * 驳回 → 已退回（渠道可重新推送）；已确认/已使用不允许重推。
 */
public enum PreApplyStatus {

    PENDING_CONFIRM,
    CONFIRMED,
    RETURNED,
    USED
}
