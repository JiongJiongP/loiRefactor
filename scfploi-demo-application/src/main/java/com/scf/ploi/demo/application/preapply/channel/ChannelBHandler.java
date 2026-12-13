package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.port.PartnerBasicInfoPort;
import com.scf.ploi.demo.application.preapply.service.PreApplyProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** 渠道 B 按分计价，复用项目查询后再通过外部端口补充申请资料。 */
@Component
@RequiredArgsConstructor
public class ChannelBHandler implements ChannelPreApplyHandler {

    /** 与渠道 A 共用的项目查询。 */
    private final PreApplyProjectService projectService;
    /** 接入方基本信息端口，具体报文和调用方式由基础设施适配。 */
    private final PartnerBasicInfoPort partner;

    /** 登记渠道 B。 */
    @Override
    public String channelCode() {
        return "CHANNEL_B";
    }

    /** 把分换算为元，再由金额值对象检查精度。 */
    @Override
    public BigDecimal interpretAmount(BigDecimal amount) {
        return amount.movePointLeft(2);
    }

    /** 复用预处理查得的关联客户号，补充结果留给统一检查和审计。 */
    @Override
    public void process(PreApplyContext context) {
        projectService.queryProjectInfo(context);
        String partnerNo = context.getCustomerChannelInfo().getPartnerCustomerNo();
        context.supplementPartnerInfo(partner.queryBasicInfo(partnerNo));
    }
}
