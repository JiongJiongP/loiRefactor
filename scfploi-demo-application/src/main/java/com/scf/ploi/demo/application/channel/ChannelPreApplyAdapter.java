package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;

/**
 * 前置层渠道适配器：把某一接入方的原始报文翻译成标准预申请模型。
 * 实现类在 infrastructure（infrastructure 依赖 application，见设计文档 §5.2）。
 * 新增渠道 = 新增一个实现，主流程零改动（三板斧第一斧）。
 */
public interface ChannelPreApplyAdapter {

    String channelCode();

    StandardPreApplyCommand toStandard(L601RequestDTO raw);
}
