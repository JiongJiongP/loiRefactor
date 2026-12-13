package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.port.ChannelCFilePort;
import com.scf.ploi.demo.application.preapply.spi.AttachmentDownloadExtension;
import com.scf.ploi.demo.domain.shared.Attachment;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 渠道 C 注册专属下载后，标准预处理自动跳过通用下载。 */
@Component
@RequiredArgsConstructor
public class ChannelCAttachmentDownloadExtension implements AttachmentDownloadExtension {

    /** 单文件外呼仍通过端口交给基础设施适配器。 */
    private final ChannelCFilePort filePort;

    /** 仅替换渠道 C 的文件来源。 */
    @Override
    public String channelCode() {
        return "CHANNEL_C";
    }

    /** 下载失败时直接中止申请，避免再用通用文件服务重复下载。 */
    @Override
    public String download(Attachment file) {
        return filePort.download(file);
    }
}
