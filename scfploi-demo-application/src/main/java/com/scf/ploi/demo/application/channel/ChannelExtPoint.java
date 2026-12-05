package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;

/**
 * 编排层扩展点（三板斧第三斧）：标准流程上预留的挂载位，默认空实现。
 * 个别渠道的个性化需求以插件形式挂载，未实现的渠道走默认无操作。
 */
public interface ChannelExtPoint {

    /** 归属渠道编码（注册表路由键）。 */
    String channelCode();

    default void beforeSave(StandardPreApplyContext ctx) {
    }

    default void afterCreated(PreApplicationDO preApply) {
    }
}
