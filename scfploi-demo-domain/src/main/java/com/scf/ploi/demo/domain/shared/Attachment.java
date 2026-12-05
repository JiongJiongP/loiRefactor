package com.scf.ploi.demo.domain.shared;

import lombok.Value;

/**
 * 附件值对象（预申请附件清单项）。
 */
@Value
public class Attachment {

    String fileName;
    String fileUrl;
}
