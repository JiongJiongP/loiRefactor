package com.scf.ploi.demo.application.preapply.command;

import com.scf.ploi.demo.application.preapply.channel.ChannelPreApplyHandler;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 将已通过公共字段校验的原始命令转换为统一的业务值，工厂不查询外部系统。 */
@Component
public class StandardPreApplyCommandFactory {

    /** 使用管道选定的字段策略创建标准命令，渠道补充资料留给上下文。 */
    public StandardPreApplyCommand create(PreApplyCommand input, ChannelPreApplyHandler channel) {
        // 必须先换算为主货币单位，再按领域规则检查金额精度和期限。
        Money amount = Money.of(channel.interpretAmount(input.getAmount()), input.getCurrency());
        DateRange period = DateRange.of(input.getStartDate(), input.getEndDate());
        CustomerInfo customer = new CustomerInfo(input.getCustomerNo(), input.getCustomerName());
        return new StandardPreApplyCommand(input.getChannelCode(), input.getChannelBizNo(),
                input.getApplicationTime(), customer, amount, period, input.getGuaranteeType(),
                toAttachments(input.getAttachments()), input.getSigningElementNo(), input.getExtensions());
    }

    /** 将已校验的文件引用转为只读附件列表，避免渠道扩展修改原申请材料。 */
    private static List<Attachment> toAttachments(List<PreApplyCommand.FileReference> files) {
        List<Attachment> attachments = new ArrayList<>(files.size());
        for (PreApplyCommand.FileReference file : files) {
            attachments.add(Attachment.fileReference(file.getFileId(), file.getDownloadVerificationCode()));
        }
        return Collections.unmodifiableList(attachments);
    }
}
