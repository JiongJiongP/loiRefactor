package com.scf.ploi.demo.application.preapply.service;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.validator.StandardPreApplyValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 渠道补充资料后必须经过的公共流程，全部通过后才进入保存事务。 */
@Service
@RequiredArgsConstructor
public class StandardPreApplyProcessService {

    /** 校验最终客户资料及业务金额。 */
    private final StandardPreApplyValidator validator;
    /** 完成渠道专属下载，并统一核对材料。 */
    private final PreApplyAttachmentService attachmentService;
    /** 根据已核验资料补充标准申请要素。 */
    private final PreApplyEnrichmentService enrichmentService;

    /** 所有接入方共享相同的最终检查顺序，渠道处理器无需逐个调用这些步骤。 */
    public void process(PreApplyContext context) {
        // 需要专属下载的渠道可先完成合同等前置业务，失败时无需下载。
        attachmentService.downloadChannelFiles(context);

        // 后置校验需要完整的渠道资料和文件下载结果。
        validator.validateApplicationInfo(context);
        validator.validateBusinessAmount(context);
        attachmentService.validateAttachments(context);

        // 资料完整后再准备开立申请要素。
        enrichmentService.enrichApplication(context);
    }
}
