package com.scf.ploi.demo.application.preapply.service;

import com.scf.ploi.demo.application.preapply.channel.ChannelPreApplyHandler;
import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.command.StandardPreApplyCommand;
import com.scf.ploi.demo.application.preapply.command.StandardPreApplyCommandFactory;
import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import com.scf.ploi.demo.application.preapply.spi.ChannelValidationExtension;
import com.scf.ploi.demo.application.preapply.spi.CustomerIdentityExtension;
import com.scf.ploi.demo.application.preapply.spi.CustomerRelationExtension;
import com.scf.ploi.demo.application.preapply.spi.PreApplyExtensionRegistry;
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
    /** 查询客户主数据，并提供默认的接入方关联查询。 */
    private final CustomerQueryPort customerQuery;
    /** 按渠道选择增强校验、身份解析及关联查询实现。 */
    private final PreApplyExtensionRegistry extensions;
    /** 承接走通用文件服务的申请材料。 */
    private final PreApplyAttachmentService attachmentService;

    /** 返回本次申请独享的上下文，供渠道处理器补充资料并交由保存服务消费。 */
    public PreApplyContext prepare(PreApplyCommand input, ChannelPreApplyHandler channel) {
        // 公共字段规则始终执行，渠道只能追加报文校验。
        String channelCode = input.getChannelCode();
        validator.validateFields(input);
        extensions.find(ChannelValidationExtension.class, channelCode).ifPresent(ext -> ext.validate(input));

        // 允许不同来源的客户标识，后续统一使用解析并校验过的银行客户号。
        String customerNo = resolveCustomerNo(input);
        validator.validateCustomerNo(customerNo);
        StandardPreApplyCommand command = commandFactory.create(input, channel, customerNo);

        // 一次客户查询同时完成存在性判断并保留客户资料，查无客户时停止后续调用。
        CustomerInfo customer = customerQuery.queryCustomer(customerNo)
                .orElseThrow(() -> new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND, "申请客户号不存在"));
        CustomerChannelInfo relation = queryRelation(customer.getCustomerNo(), channelCode);
        PreApplyContext context = new PreApplyContext(command, customer, relation);
        validator.validateBusiness(context);

        // 通用材料在进入渠道处理器前就绪，专属材料留到渠道补充资料之后。
        attachmentService.prepareDownloads(context);
        return context;
    }

    /** 缺少身份扩展时沿用报文客户号。扩展返回空值时交给公共校验拒绝。 */
    private String resolveCustomerNo(PreApplyCommand input) {
        CustomerIdentityExtension extension = extensions.find(CustomerIdentityExtension.class, input.getChannelCode())
                .orElse(null);
        return extension == null ? input.getCustomerNo() : extension.resolveCustomerNo(input);
    }

    /** 仅在未登记渠道扩展时调用默认端口，避免查询两次或混用其他渠道的身份。 */
    private CustomerChannelInfo queryRelation(String customerNo, String channelCode) {
        CustomerRelationExtension extension = extensions.find(CustomerRelationExtension.class, channelCode).orElse(null);
        CustomerChannelInfo relation = extension == null ? customerQuery.queryChannelInfo(customerNo, channelCode)
                : extension.queryChannelInfo(customerNo, channelCode);
        if (relation == null || !channelCode.equals(relation.getChannelCode())) {
            throw new IllegalStateException("客户关联信息缺失或接入方不匹配");
        }
        return relation;
    }
}
