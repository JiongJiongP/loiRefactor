package com.scf.ploi.demo.application.preapply.channel;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.port.ChannelCFilePort;
import com.scf.ploi.demo.application.preapply.service.PreApplyAttachmentService;
import com.scf.ploi.demo.application.preapply.service.PreApplyContractService;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 渠道 C 先校验交易方式，再组合合同查询和专属文件下载。 */
@Component
@RequiredArgsConstructor
public class ChannelCHandler implements ChannelPreApplyHandler {

    /** 与渠道 A 共用的合同查询。 */
    private final PreApplyContractService contractService;
    /** 复用附件遍历和结果整理逻辑。 */
    private final PreApplyAttachmentService attachmentService;
    /** 渠道 C 的文件服务只负责下载单份材料。 */
    private final ChannelCFilePort filePort;

    /** 登记渠道 C。 */
    @Override
    public String channelCode() {
        return "CHANNEL_C";
    }

    /** 专属下载替代通用下载，避免同一份材料被下载两次。 */
    @Override
    public boolean usesCustomDownload() {
        return true;
    }

    /** 增量字段校验失败时不查合同、不下载文件。 */
    @Override
    public void process(PreApplyContext context) {
        validateTradeMode(context);
        contractService.queryContractInfo(context);
        attachmentService.downloadFiles(context, filePort::download);
    }

    /** 交易方式仅对渠道 C 必填，保持其他接入方的公共报文不变。 */
    private void validateTradeMode(PreApplyContext context) {
        Object tradeMode = context.getCommand().getExtra().get("tradeMode");
        if (!(tradeMode instanceof String) || ((String) tradeMode).trim().isEmpty()) {
            throw new BusinessException(ErrorCode.TRADE_MODE_REQUIRED, "CHANNEL_C 必须提供 tradeMode");
        }
    }
}
