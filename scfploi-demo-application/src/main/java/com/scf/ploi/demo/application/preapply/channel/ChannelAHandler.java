package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.service.PreApplyContractService;
import com.scf.ploi.demo.application.preapply.service.PreApplyProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 渠道 A 沿用标准金额单位和通用下载，组合项目与合同两项公共能力。 */
@Component
@RequiredArgsConstructor
public class ChannelAHandler implements ChannelPreApplyHandler {

    /** 与渠道 B 共用的项目查询。 */
    private final PreApplyProjectService projectService;
    /** 与渠道 C 共用的合同查询。 */
    private final PreApplyContractService contractService;

    /** 登记渠道 A。 */
    @Override
    public String channelCode() {
        return "CHANNEL_A";
    }

    /** 先准备项目资料，再查询关联交易合同。 */
    @Override
    public void process(PreApplyContext context) {
        projectService.queryProjectInfo(context);
        contractService.queryContractInfo(context);
    }
}
