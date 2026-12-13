package com.scf.ploi.demo.application.preapply.context;

import com.scf.ploi.demo.domain.shared.Attachment;
import lombok.Value;

/** 单个文件的下载结果，区分渠道原始引用与本次处理得到的本地标识。 */
@Value
public class DownloadedFile {

    /** 原始引用随预申请保存，便于后续使用文件 ID 和校验码。 */
    Attachment source;
    /** 演示环境只生成示例标识，不读写文件。 */
    String localFileId;
}
