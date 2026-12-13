package com.scf.ploi.demo.application.preapply.spi;

/** L601 应用层 SPI。Spring 收集实现类，每个接入方只实现有差异的步骤。 */
public interface PreApplyExtension {

    /** 与渠道处理器使用同一编码，单独注册扩展不能开通新渠道。 */
    String channelCode();
}
