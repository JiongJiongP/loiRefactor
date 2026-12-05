package com.scf.ploi.demo.domain.loi.model;

/**
 * 可用动作（actions 查询的唯一事实来源，见 LoiApplicationDO.allowedActions）。
 */
public enum ApplyAction {

    ACCEPT,
    CONFIRM_CREDIT_INFO,
    START_APPROVAL,
    SEND_TO_WORKFLOW,
    RESEND_TO_WORKFLOW,
    ROLLBACK,
    BOOK_AND_ISSUE
}
