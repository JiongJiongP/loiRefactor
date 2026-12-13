package com.scf.ploi.demo.application.preapply.spi;

import com.scf.ploi.demo.domain.shared.Attachment;

/** 接入方专属下载替代通用下载，渠道资料补充完成后调用。 */
public interface AttachmentDownloadExtension extends PreApplyExtension {

    /** 下载一份文件并返回本地标识，清单遍历及完整性检查由标准流程负责。 */
    String download(Attachment file);
}
