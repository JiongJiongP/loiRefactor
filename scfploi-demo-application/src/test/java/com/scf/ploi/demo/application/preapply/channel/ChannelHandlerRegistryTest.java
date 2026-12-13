package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.domain.shared.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证增加渠道时可以独立登记策略，并在统一金额字段上解释单位。 */
class ChannelHandlerRegistryTest {

    /** 渠道 D 的万元金额在构造领域金额之前换算，避免误拒绝合法精度。 */
    @Test
    void channelD_convertsWanYuan() {
        assertThat(new ChannelDHandler().interpretAmount(new BigDecimal("12.3456")))
                .isEqualByComparingTo("123456");
    }

    /** 渠道 E 采用统一报文中金额字段的默认主单位。 */
    @Test
    void channelE_usesStandardAmount() {
        assertThat(new ChannelEHandler().interpretAmount(new BigDecimal("123456.78")))
                .isEqualByComparingTo("123456.78");
    }

    /** 路由只依赖接入方编码，可以独立登记两个不同的策略。 */
    @Test
    void resolver_routesByChannelCode() {
        ChannelDHandler d = new ChannelDHandler();
        ChannelEHandler e = new ChannelEHandler();
        ChannelHandlerRegistry resolver = new ChannelHandlerRegistry(Arrays.asList(d, e));

        assertThat(resolver.resolve(PreApplyCommand.builder().channelCode("CHANNEL_D").build())).isSameAs(d);
        assertThat(resolver.resolve(PreApplyCommand.builder().channelCode("CHANNEL_E").build())).isSameAs(e);
    }

    /** 未登记的渠道不进入标准流程。 */
    @Test
    void resolver_unknownChannel_throws() {
        ChannelHandlerRegistry resolver = new ChannelHandlerRegistry(Collections.singletonList(new ChannelDHandler()));

        assertThatThrownBy(() -> resolver.resolve(PreApplyCommand.builder().channelCode("UNKNOWN").build()))
                .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("CHANNEL_UNSUPPORTED");
    }

    /** 重复的渠道编码应在注册时拒绝，避免依赖组件加载顺序。 */
    @Test
    void duplicateHandlerFailsRegistration() {
        assertThatThrownBy(() -> new ChannelHandlerRegistry(Arrays.asList(new ChannelDHandler(), new ChannelDHandler())))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("CHANNEL_D");
    }
}
