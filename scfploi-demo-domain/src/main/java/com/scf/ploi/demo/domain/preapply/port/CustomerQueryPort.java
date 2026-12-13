package com.scf.ploi.demo.domain.preapply.port;

import com.scf.ploi.demo.domain.preapply.model.CustomerChannelInfo;
import com.scf.ploi.demo.domain.shared.CustomerInfo;

import java.util.Optional;

/** 客户系统端口，查询客户资料和指定接入方的关联信息。 */
public interface CustomerQueryPort {

    /** 查无客户返回空，查询异常向上抛出，避免把系统故障当作客户不存在。 */
    Optional<CustomerInfo> queryCustomer(String customerNo);

    /** 使用已确认的客户号查询当前接入方的关联资料。 */
    CustomerChannelInfo queryChannelInfo(String customerNo, String channelCode);
}
