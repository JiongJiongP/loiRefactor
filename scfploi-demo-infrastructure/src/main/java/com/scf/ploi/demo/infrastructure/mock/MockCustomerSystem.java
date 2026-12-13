package com.scf.ploi.demo.infrastructure.mock;

import com.scf.ploi.demo.domain.preapply.model.CustomerChannelInfo;
import com.scf.ploi.demo.domain.preapply.port.CustomerQueryPort;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** 客户系统演示实现，日志只标识步骤，不输出客户资料。 */
@Slf4j
@Component
public class MockCustomerSystem implements CustomerQueryPort {

    /** 默认客户存在，模拟的主数据名称仅供预处理使用，保留申请报文中的原始名称。 */
    @Override
    public Optional<CustomerInfo> queryCustomer(String customerNo) {
        log.info("[L601 DEMO] 查询客户基本信息，默认客户存在");
        return Optional.of(new CustomerInfo(customerNo, "演示客户"));
    }

    /** 模拟关联查询，演示同一客户在不同接入方使用不同的编号。 */
    @Override
    public CustomerChannelInfo queryChannelInfo(String customerNo, String channelCode) {
        log.info("[L601 DEMO] 查询客户关联接入方信息，返回示例关联编号");
        return new CustomerChannelInfo(channelCode, channelCode + "-" + customerNo);
    }
}
