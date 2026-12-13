package com.scf.ploi.demo.application.preapply.port;

import com.scf.ploi.demo.domain.shared.Attachment;

/** 渠道 C 专属文件服务的调用边界，不传递完整业务上下文。 */
public interface ChannelCFilePort {

    /** 根据渠道文件引用获取材料，返回本地文件标识。 */
    String download(Attachment file);
}
