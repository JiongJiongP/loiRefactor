package com.scf.ploi.demo.domain.preapply.port;

import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;

import java.util.Optional;

/**
 * 三方预申请仓储端口。
 * <p>
 * save 契约：全量覆盖式保存（重推清空 reviewReason 必须真正落库），
 * 实现不得用默认跳过 null 字段的 updateById（实施指南 §5）。
 */
public interface PreApplicationRepository {

    Optional<PreApplicationDO> findById(PreApplyId id);

    /** 幂等检查查询：channelCode + channelBizNo 唯一定位一笔预申请（三板斧标准层第一步）。 */
    Optional<PreApplicationDO> findByChannelBizNo(String channelCode, String channelBizNo);

    void save(PreApplicationDO preApplication);
}
