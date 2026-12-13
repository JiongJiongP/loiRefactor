package com.scf.ploi.demo.domain.shared;

import lombok.ToString;
import lombok.Value;

/**
 * 预申请附件值对象，支持 L601 文件引用及历史名称和下载地址。
 */
@Value
public class Attachment {

    /** 存量附件的文件名称。 */
    String fileName;
    /** 存量附件的下载地址。 */
    String fileUrl;
    /** L601 文件服务分配的文件 ID。 */
    String fileId;
    /** L601 文件下载校验码，排除在对象文本表示之外。 */
    @ToString.Exclude
    String downloadVerificationCode;

    /** 恢复历史名称和地址格式的附件。 */
    public Attachment(String fileName, String fileUrl) {
        this(fileName, fileUrl, null, null);
    }

    /** 初始化一种存储表示，历史附件和 L601 引用各使用一组字段。 */
    private Attachment(String fileName, String fileUrl, String fileId, String downloadVerificationCode) {
        this.fileName = fileName;
        this.fileUrl = fileUrl;
        this.fileId = fileId;
        this.downloadVerificationCode = downloadVerificationCode;
    }

    /** 保存 L601 文件引用供后续按 ID 和校验码获取附件。 */
    public static Attachment fileReference(String fileId, String downloadVerificationCode) {
        return new Attachment(null, null, fileId, downloadVerificationCode);
    }
}
