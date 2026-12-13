package com.scf.ploi.demo.application.preapply.validator;

import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** L601 公共字段和业务校验。渠道增量字段由校验扩展负责。 */
@Component
public class StandardPreApplyValidator {

    /** 记录演示步骤，避免将客户信息和附件凭证写入日志。 */
    private static final Logger log = LoggerFactory.getLogger(StandardPreApplyValidator.class);

    /** 区分缺失渠道编码与提供了未登记的渠道编码。 */
    public static void validateChannel(PreApplyCommand input) {
        if (input == null) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "预申请命令不能为空");
        }
        requireText(input.getChannelCode(), "渠道编码", 20);
    }

    /** 在金额换算和客户查询前，检查统一报文的必填项、字段长度和附件完整性。 */
    public void validateFields(PreApplyCommand input) {
        requireText(input.getChannelBizNo(), "渠道申请 ID", 64);
        if (input.getApplicationTime() == null) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "申请时间不能为空");
        }
        requireText(input.getCustomerName(), "客户名称", 128);
        requireText(input.getSigningElementNo(), "签约要素号", 40);
        requireText(input.getCurrency(), "币种", 8);
        if (input.getAmount() == null) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "保函金额不能为空");
        }
        if (input.getStartDate() == null || input.getEndDate() == null) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "起止日不能为空");
        }
        // 保函品种在预申请阶段可省略，提供时必须满足存储长度限制。
        if (input.getGuaranteeType() != null && input.getGuaranteeType().length() > 64) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "保函品种不能超过 64 位");
        }
        // 附件列表可为空，每个已提交的文件必须同时提供标识和下载凭证。
        for (PreApplyCommand.FileReference file : input.getAttachments()) {
            if (file == null || blank(file.getFileId()) || blank(file.getDownloadVerificationCode())) {
                throw new BusinessException(ErrorCode.INVALID_PARAM, "附件必须提供文件 ID 和下载校验码");
            }
        }
    }

    /** 所有身份解析路径均需给出有效的银行客户号，之后才能查询客户。 */
    public void validateCustomerNo(String customerNo) {
        requireText(customerNo, "客户号", 32);
    }

    /** 复用已查询的资料进行业务检查，演示环境默认放行，正式申请仍会校验签约要素。 */
    public void validateBusiness(PreApplyContext context) {
        // 客户状态和签约关系均为预留业务步骤，不输出客户资料或文件凭证。
        log.info("[L601 DEMO] 客户状态检查占位，默认允许申请");
        log.info("[L601 DEMO] 客户签约关系检查占位，默认通过");
    }

    /** 核对本次关联身份，防止将其他客户的接入方资料用于当前申请。 */
    public void validateApplicationInfo(PreApplyContext context) {
        // 未补充外部资料的渠道继续使用标准申请信息。
        if (context.getPartnerBasicInfo() == null) {
            return;
        }
        String expected = context.getCustomerChannelInfo().getPartnerCustomerNo();
        if (blank(expected) || !expected.equals(context.getPartnerBasicInfo().getPartnerCustomerNo())) {
            throw new BusinessException(ErrorCode.CUSTOMER_MISMATCH, "接入方返回的客户与申请关联客户不一致");
        }
    }

    /** 金额本身已由领域值对象校验，合同和项目金额关系只保留演示步骤。 */
    public void validateBusinessAmount(PreApplyContext context) {
        log.info("[L601 DEMO] 核对申请金额与项目、合同金额，默认通过");
    }

    /** 统一拒绝空白文本及超长字段，避免到写库阶段才发现报文错误。 */
    private static void requireText(String value, String field, int maxLength) {
        if (blank(value)) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, field + "不能为空");
        }
        if (value.length() > maxLength) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, field + "不能超过 " + maxLength + " 位");
        }
    }

    /** 全空白字段与未提供字段按同一规则处理。 */
    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
