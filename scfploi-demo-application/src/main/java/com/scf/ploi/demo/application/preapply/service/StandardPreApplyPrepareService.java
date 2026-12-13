package com.scf.ploi.demo.application.preapply.service;

import com.scf.ploi.demo.application.preapply.channel.ChannelPreApplyHandler;
import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.command.StandardPreApplyCommand;
import com.scf.ploi.demo.application.preapply.command.StandardPreApplyCommandFactory;
import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.validator.StandardPreApplyValidator;
import com.scf.ploi.demo.domain.preapply.model.CustomerChannelInfo;
import com.scf.ploi.demo.domain.preapply.port.CustomerQueryPort;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 首推和重推共用的预处理流程，在保存事务外完成公共检查、客户查询及通用附件下载。 */
@Service
@RequiredArgsConstructor
public class StandardPreApplyPrepareService {

    /** 统一检查原始报文和客户业务条件。 */
    private final StandardPreApplyValidator validator;
    /** 将公共字段转换为具有统一业务语义的命令。 */
    private final StandardPreApplyCommandFactory commandFactory;
    /** 读取客户主数据及其在当前接入方的关联身份。 */
    private final CustomerQueryPort customerQuery;
    /** 承接走通用文件服务的申请材料。 */
    private final PreApplyAttachmentService attachmentService;

    /** 返回本次申请独享的上下文，供渠道处理器补充资料并交由保存服务消费。 */
    public PreApplyContext prepare(PreApplyCommand input, ChannelPreApplyHandler channel) {
        // 路由已确认渠道身份，公共字段、金额和期限校验均在外呼前完成。
        validator.validateFields(input);
        StandardPreApplyCommand command = commandFactory.create(input, channel);

        // 一次客户查询同时完成存在性判断并保留客户资料，查无客户时停止后续调用。
        CustomerInfo customer = customerQuery.queryCustomer(command.getCustomer().getCustomerNo())
                .orElseThrow(() -> new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND, "申请客户号不存在"));
        CustomerChannelInfo relation = customerQuery.queryChannelInfo(customer.getCustomerNo(), command.getChannelCode());
        PreApplyContext context = new PreApplyContext(command, customer, relation);
        validator.validateBusiness(context);

        // 专属下载交给接入方处理，同一批附件不能同时走两条下载路径。
        if (!channel.usesCustomDownload()) {
            attachmentService.downloadCommonFiles(context);
        }
        return context;
    }
}
