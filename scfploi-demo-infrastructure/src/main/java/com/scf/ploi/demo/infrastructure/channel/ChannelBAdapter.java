package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.application.preapply.context.PartnerBasicInfo;
import com.scf.ploi.demo.application.preapply.port.PartnerBasicInfoPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 渠道 B 基本信息接口的演示适配器，业务执行顺序由应用层控制。 */
@Slf4j
@Component
public class ChannelBAdapter implements PartnerBasicInfoPort {

    /** 模拟外部接口响应，转换为内部资料对象，日志不记录客户号。 */
    @Override
    public PartnerBasicInfo queryBasicInfo(String partnerCustomerNo) {
        log.info("[L601 DEMO] 渠道 B 查询接入方基本信息，返回示例项目资料");
        return new PartnerBasicInfo(partnerCustomerNo, "演示项目");
    }
}
