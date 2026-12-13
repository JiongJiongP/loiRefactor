package com.scf.ploi.demo.application.preapply.spi;

import com.scf.ploi.demo.domain.preapply.model.CustomerChannelInfo;

/** 替换客户关联关系的查询来源，默认走客户查询端口。 */
public interface CustomerRelationExtension extends PreApplyExtension {

    /** 根据已经确认存在的客户号和当前接入方查询关联身份。 */
    CustomerChannelInfo queryChannelInfo(String customerNo, String channelCode);
}
