package com.scf.ploi.demo.infrastructure.channel;

import com.scf.ploi.demo.application.preapply.port.ChannelCFilePort;
import com.scf.ploi.demo.domain.shared.Attachment;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 渠道 C 文件接口的演示适配器，只处理单份文件的外部调用。 */
@Slf4j
@Component
public class ChannelCAdapter implements ChannelCFilePort {

    /** 返回模拟的本地文件标识，日志不输出文件引用或下载凭证。 */
    @Override
    public String download(Attachment file) {
        log.info("[L601 DEMO] 渠道 C 专属附件下载占位");
        return "channel-c-" + file.getFileId();
    }
}
