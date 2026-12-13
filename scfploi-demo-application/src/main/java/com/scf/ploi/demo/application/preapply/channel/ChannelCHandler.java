package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.service.PreApplyContractService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 渠道 C 负责编排合同查询，字段校验和专属下载分别由对应 SPI 承接。 */
@Component
@RequiredArgsConstructor
public class ChannelCHandler implements ChannelPreApplyHandler {

    /** 与渠道 A 共用的合同查询。 */
    private final PreApplyContractService contractService;
    /** 登记渠道 C。 */
    @Override
    public String channelCode() {
        return "CHANNEL_C";
    }

    /** 合同查询成功后才允许进入专属下载阶段。 */
    @Override
    public void process(PreApplyContext context) {
        contractService.queryContractInfo(context);
    }
}
