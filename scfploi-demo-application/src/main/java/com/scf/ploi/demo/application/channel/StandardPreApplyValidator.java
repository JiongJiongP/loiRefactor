package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import org.springframework.stereotype.Component;

/**
 * 标准层必填校验（三板斧标准层的独立职责）。
 * <p>
 * 从 {@link StandardPreApplyPipeline} 抽出：管道只依赖本组件完成标准层校验，
 * 校验规则变更（新增必填项 / 调整长度限制）无需再改动管道主流程（开闭原则）。
 * 标准层校验是「全渠道共用」的稳定规则，故用单一组件而非按渠道注册；
 * 渠道差异校验仍在前置层 adapter 或编排层扩展点承载。
 */
@Component
public class StandardPreApplyValidator {

    /** 必填校验：渠道业务流水号（幂等键，≤64）/ 客户号 / 客户名 / 签约要素号。金额与日期已由值对象校验。 */
    public void validate(StandardPreApplyCommand command) {
        if (blank(command.getChannelBizNo()) || command.getChannelBizNo().length() > 64) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "渠道业务流水号不能为空且不超过 64 位");
        }
        if (command.getCustomer() == null || blank(command.getCustomer().getCustomerNo())) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "客户号不能为空");
        }
        if (command.getCustomer() == null || blank(command.getCustomer().getCustomerName())) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "客户名称不能为空");
        }
        if (blank(command.getSigningElementNo())) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "签约要素号不能为空");
        }
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
