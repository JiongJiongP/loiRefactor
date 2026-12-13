package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.port.PartnerBasicInfoPort;
import com.scf.ploi.demo.application.preapply.service.PreApplyContractService;
import com.scf.ploi.demo.application.preapply.service.PreApplyProjectService;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** 使用相同的 amount 字段验证接入方约定各自生效。 */
class ChannelHandlerTest {

    /** 同一个 10000，渠道 A 按元解释，渠道 B 按分解释。 */
    @Test
    void sameAmount_usesChannelUnits() {
        BigDecimal amount = new BigDecimal("10000");

        PreApplyProjectService projects = new PreApplyProjectService();
        ChannelAHandler a = new ChannelAHandler(projects, new PreApplyContractService());
        ChannelBHandler b = new ChannelBHandler(projects, mock(PartnerBasicInfoPort.class));
        assertThat(a.interpretAmount(amount)).isEqualByComparingTo("10000");
        assertThat(b.interpretAmount(amount)).isEqualByComparingTo("100");
    }
}
