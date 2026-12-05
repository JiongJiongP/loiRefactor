package com.scf.ploi.general.infrastructure.persistence;

import com.scf.ploi.general.domain.model.SigningElementDO;
import com.scf.ploi.general.domain.model.SigningElementStatus;
import com.scf.ploi.general.domain.port.SigningElementRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class SigningElementRepositoryImpl implements SigningElementRepository {

    private final SigningElementMapper mapper;

    public SigningElementRepositoryImpl(SigningElementMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<SigningElementDO> findById(String signingElementNo) {
        SigningElementPO po = mapper.selectById(signingElementNo);
        if (po == null) {
            return Optional.empty();
        }
        SigningElementDO e = SigningElementDO.create(po.getSigningElementNo(), po.getCustomerNo(),
                po.getCustomerName(), po.getOrgNo(), po.getSubjectNo(), po.getCreditLimit(),
                po.getContractInstanceNo());
        return Optional.of(e);
    }

    @Override
    public void save(SigningElementDO element) {
        SigningElementPO po = new SigningElementPO();
        po.setSigningElementNo(element.getSigningElementNo());
        po.setCustomerNo(element.getCustomerNo());
        po.setCustomerName(element.getCustomerName());
        po.setOrgNo(element.getOrgNo());
        po.setSubjectNo(element.getSubjectNo());
        po.setCreditLimit(element.getCreditLimit());
        po.setContractInstanceNo(element.getContractInstanceNo());
        po.setStatus(element.getStatus() == null ? SigningElementStatus.ACTIVE.name() : element.getStatus().name());
        if (mapper.selectById(po.getSigningElementNo()) == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
    }
}
