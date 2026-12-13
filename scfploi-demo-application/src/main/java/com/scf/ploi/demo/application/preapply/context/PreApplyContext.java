package com.scf.ploi.demo.application.preapply.context;

import com.scf.ploi.demo.application.preapply.command.StandardPreApplyCommand;
import com.scf.ploi.demo.domain.preapply.model.CustomerChannelInfo;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** 单次预申请的业务上下文。标准资料只读，渠道处理器按需补充接入方信息和下载结果。 */
@Getter
public class PreApplyContext {

    /** 已校验并统一金额单位的申请，保留接入方提交的客户名称。 */
    private final StandardPreApplyCommand command;
    /** 客户系统返回的主数据，供业务校验和渠道查询复用。 */
    private final CustomerInfo customerInfo;
    /** 当前客户在本次渠道的关联身份。 */
    private final CustomerChannelInfo customerChannelInfo;
    /** 通用下载和渠道专属下载共用的结果，按报文顺序排列。 */
    private List<DownloadedFile> downloadedFiles = Collections.emptyList();
    /** 仅需要外呼补充资料的接入方提供。 */
    private PartnerBasicInfo partnerBasicInfo;

    /** 公共客户查询完成后构建上下文，后续处理不能替换申请或关联身份。 */
    public PreApplyContext(StandardPreApplyCommand command, CustomerInfo customerInfo,
                           CustomerChannelInfo customerChannelInfo) {
        this.command = command;
        this.customerInfo = customerInfo;
        this.customerChannelInfo = customerChannelInfo;
    }

    /** 保存接入方补充的基本信息，避免后续步骤重复外呼。 */
    public void supplementPartnerInfo(PartnerBasicInfo info) {
        // 渠道已发起查询时，空响应不能等同于无需补充资料。
        if (info == null) {
            throw new IllegalStateException("接入方未返回基本信息");
        }
        this.partnerBasicInfo = info;
    }

    /** 每次申请只接受一批完整的下载结果，防止重复下载或覆盖原有材料。 */
    public void completeDownloads(List<DownloadedFile> files) {
        if (!downloadedFiles.isEmpty()) {
            throw new IllegalStateException("本次申请已处理附件");
        }
        List<Attachment> sources = files.stream().map(DownloadedFile::getSource).collect(Collectors.toList());
        if (!command.getAttachments().equals(sources)) {
            throw new IllegalStateException("下载结果与申请附件不一致");
        }
        downloadedFiles = Collections.unmodifiableList(new ArrayList<>(files));
    }

    /** 在进入保存事务前核对材料数量，遗漏专属下载时禁止静默丢失附件。 */
    public void requireCompleteDownloads() {
        if (downloadedFiles.size() != command.getAttachments().size()) {
            throw new IllegalStateException("预申请附件尚未处理完成");
        }
    }

    /** 聚合只保存核对过的原始引用，不持久化临时下载标识。 */
    public List<Attachment> attachmentsForSave() {
        requireCompleteDownloads();
        return command.getAttachments();
    }
}
