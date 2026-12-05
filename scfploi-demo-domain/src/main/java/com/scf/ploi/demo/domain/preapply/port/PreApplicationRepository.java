package com.scf.ploi.demo.domain.preapply.port;

import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;

import java.util.Optional;

public interface PreApplicationRepository {

    Optional<PreApplicationDO> findById(PreApplyId id);

    Optional<PreApplicationDO> findByChannelBizNo(String channelCode, String channelBizNo);

    void save(PreApplicationDO preApplication);
}
