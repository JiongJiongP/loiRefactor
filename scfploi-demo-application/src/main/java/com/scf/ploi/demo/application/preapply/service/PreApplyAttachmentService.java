package com.scf.ploi.demo.application.preapply.service;

import com.scf.ploi.demo.application.preapply.context.DownloadedFile;
import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.spi.AttachmentDownloadExtension;
import com.scf.ploi.demo.application.preapply.spi.PreApplyExtensionRegistry;
import com.scf.ploi.demo.domain.shared.Attachment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 公共附件处理，演示环境仅生成下载结果，不访问文件系统。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PreApplyAttachmentService {

    /** 前后两个阶段使用同一份启动时登记的下载策略，确保两条路径互斥。 */
    private final PreApplyExtensionRegistry extensions;

    /** 公共预处理只下载没有专属文件服务的渠道材料。 */
    public void prepareDownloads(PreApplyContext context) {
        if (!extensions.find(AttachmentDownloadExtension.class, context.getCommand().getChannelCode()).isPresent()) {
            downloadCommonFiles(context);
        }
    }

    /** 渠道补充成功后执行专属下载，未注册的渠道已经完成通用下载。 */
    public void downloadChannelFiles(PreApplyContext context) {
        extensions.find(AttachmentDownloadExtension.class, context.getCommand().getChannelCode())
                .ifPresent(extension -> downloadFiles(context, extension::download));
    }

    /** 通用下载只生成演示文件标识，标准渠道在公共预处理期间执行。 */
    public void downloadCommonFiles(PreApplyContext context) {
        downloadFiles(context, file -> {
            log.info("[L601 DEMO] 通用附件下载占位");
            return "common-" + file.getFileId();
        });
    }

    /** 两种下载路径复用空清单处理、顺序遍历和结果回填，仅单个文件的下载方式不同。 */
    private void downloadFiles(PreApplyContext context, Function<Attachment, String> download) {
        List<Attachment> files = context.getCommand().getAttachments();
        if (files.isEmpty()) {
            return;
        }
        // 全部成功后一次性回填，避免使用部分下载成功的材料。
        context.completeDownloads(files.stream()
                .map(file -> new DownloadedFile(file, download.apply(file)))
                .collect(Collectors.toList()));
    }

    /** 渠道处理完成后统一校验材料是否齐备，未返回本地标识时停止保存。 */
    public void validateAttachments(PreApplyContext context) {
        context.requireCompleteDownloads();
        for (DownloadedFile file : context.getDownloadedFiles()) {
            if (file.getLocalFileId() == null || file.getLocalFileId().trim().isEmpty()) {
                throw new IllegalStateException("预申请附件下载未返回文件标识");
            }
        }
    }
}
