package com.scf.ploi.demo.adapter.assembler;

import com.scf.ploi.demo.api.vo.L601PreApplyVO;
import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import org.springframework.stereotype.Component;

/** 将 L601 接口字段组装为应用层命令，保留接入方提交的原始金额和文件引用。 */
@Component
public class L601PreApplyAssembler {

    /** 申请 ID 映射为渠道业务流水号，扩展字段与公共字段分开传递。 */
    public PreApplyCommand toCommand(L601PreApplyVO request) {
        PreApplyCommand.PreApplyCommandBuilder command = PreApplyCommand.builder()
                .channelCode(request.getChannelCode())
                .channelBizNo(request.getApplicationId())
                .applicationTime(request.getApplicationTime())
                .customerNo(request.getCustomerNo())
                .customerName(request.getCustomerName())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .guaranteeType(request.getGuaranteeType())
                .signingElementNo(request.getSigningElementNo())
                .extensions(request.getExtensions());

        // 省略附件表示空清单，清单内的空项保留给应用层统一校验。
        if (request.getAttachments() != null) {
            for (L601PreApplyVO.AttachmentVO file : request.getAttachments()) {
                command.attachment(file == null ? null
                        : new PreApplyCommand.FileReference(file.getFileId(), file.getDownloadVerificationCode()));
            }
        }
        return command.build();
    }
}
