package com.scf.ploi.general.application;

import com.scf.ploi.general.domain.BusinessException;
import com.scf.ploi.general.domain.model.SigningElementDO;
import com.scf.ploi.general.domain.port.SigningElementRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SigningElementAppServiceTest {

    @Test
    void create_duplicate_throws() {
        SigningElementRepository repo = mock(SigningElementRepository.class);
        SigningElementDO e = SigningElementDO.create("SE001", "C001", "客户A",
                "ORG1", "SUB1", new BigDecimal("500000"), "CT001");
        when(repo.findById("SE001")).thenReturn(Optional.of(e));

        SigningElementAppService svc = new SigningElementAppService(repo);

        assertThatThrownBy(() -> svc.create(e)).isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("DUPLICATE_SIGNING_ELEMENT");
    }

    @Test
    void parties_notFound_throws() {
        SigningElementRepository repo = mock(SigningElementRepository.class);
        when(repo.findById("SE999")).thenReturn(Optional.empty());

        SigningElementAppService svc = new SigningElementAppService(repo);

        assertThatThrownBy(() -> svc.parties("SE999")).isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("SIGNING_ELEMENT_NOT_FOUND");
    }

    @Test
    void parties_found_returnsParties() {
        SigningElementRepository repo = mock(SigningElementRepository.class);
        SigningElementDO e = SigningElementDO.create("SE001", "C001", "客户A",
                "ORG1", "SUB1", new BigDecimal("500000"), "CT001");
        when(repo.findById("SE001")).thenReturn(Optional.of(e));

        SigningElementAppService svc = new SigningElementAppService(repo);

        SigningPartiesVO vo = svc.parties("SE001");
        assertThat(vo.getOrgNo()).isEqualTo("ORG1");
        assertThat(vo.getSubjectNo()).isEqualTo("SUB1");
        assertThat(vo.getContractInstanceNo()).isEqualTo("CT001");
    }

    @Test
    void detail_found_returnsInfo() {
        SigningElementRepository repo = mock(SigningElementRepository.class);
        SigningElementDO e = SigningElementDO.create("SE001", "C001", "客户A",
                "ORG1", "SUB1", new BigDecimal("500000"), "CT001");
        when(repo.findById("SE001")).thenReturn(Optional.of(e));

        SigningElementAppService svc = new SigningElementAppService(repo);

        SigningElementInfoVO vo = svc.detail("SE001");
        assertThat(vo.getCreditLimit()).isEqualByComparingTo("500000");
        assertThat(vo.getSubjectNo()).isEqualTo("SUB1");
    }
}
