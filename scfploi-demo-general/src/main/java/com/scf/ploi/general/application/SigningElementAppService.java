package com.scf.ploi.general.application;

import com.scf.ploi.general.domain.BusinessException;
import com.scf.ploi.general.domain.ErrorCode;
import com.scf.ploi.general.domain.model.SigningElementDO;
import com.scf.ploi.general.domain.port.SigningElementRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 签约要素应用服务——保函/票据产品共用的唯一入口（所有权归 general）。
 */
@Component
public class SigningElementAppService {

    private final SigningElementRepository repository;

    public SigningElementAppService(SigningElementRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void create(SigningElementDO element) {
        if (repository.findById(element.getSigningElementNo()).isPresent()) {
            throw new BusinessException(ErrorCode.DUPLICATE_SIGNING_ELEMENT,
                    "签约要素已存在：" + element.getSigningElementNo());
        }
        repository.save(element);
    }

    public boolean exists(String signingElementNo) {
        return repository.findById(signingElementNo).isPresent();
    }

    public SigningPartiesVO parties(String signingElementNo) {
        SigningElementDO e = repository.findById(signingElementNo)
                .orElseThrow(() -> new BusinessException(ErrorCode.SIGNING_ELEMENT_NOT_FOUND,
                        "签约要素不存在：" + signingElementNo));
        return new SigningPartiesVO(e.getSigningElementNo(), e.getOrgNo(), e.getSubjectNo(),
                e.getContractInstanceNo());
    }

    /** 详情页读模型：签约要素完整信息（关联额度/担保/合同实例）。 */
    public SigningElementInfoVO detail(String signingElementNo) {
        SigningElementDO e = repository.findById(signingElementNo)
                .orElseThrow(() -> new BusinessException(ErrorCode.SIGNING_ELEMENT_NOT_FOUND,
                        "签约要素不存在：" + signingElementNo));
        return new SigningElementInfoVO(e.getSigningElementNo(), e.getOrgNo(), e.getSubjectNo(),
                e.getCreditLimit(), e.getContractInstanceNo());
    }
}
