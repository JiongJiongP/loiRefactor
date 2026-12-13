package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.spi.ChannelValidationExtension;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import org.springframework.stereotype.Component;

/** 渠道 C 在统一报文上追加交易方式校验。 */
@Component
public class ChannelCValidationExtension implements ChannelValidationExtension {

    /** 只对渠道 C 的申请生效。 */
    @Override
    public String channelCode() {
        return "CHANNEL_C";
    }

    /** 交易方式必须为非空文本，缺失时无需查询客户、合同或下载文件。 */
    @Override
    public void validate(PreApplyCommand input) {
        Object tradeMode = input.getExtensions().get("tradeMode");
        if (!(tradeMode instanceof String) || ((String) tradeMode).trim().isEmpty()) {
            throw new BusinessException(ErrorCode.TRADE_MODE_REQUIRED, "CHANNEL_C 必须提供 tradeMode");
        }
    }
}
