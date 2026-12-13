package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.api.dto.SubmitLoiApplicationRequestDTO;
import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.Channel;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.model.SigningElementRef;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import com.scf.ploi.general.application.SigningElementAppService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * 正式开立申请用例（网银回调 / 直连渠道）：
 * - 字段以正式报文为准；报文带 preApplyNo 时校验客户一致并同事务将预申请标记已使用（两聚合）；
 * - 签约要素必须存在；保证金账号由网银预开、随报文传入。
 */
@Component
public class SubmitLoiApplicationService {

    private final LoiApplicationRepository loiRepository;
    private final PreApplicationRepository preApplicationRepository;
    private final SigningElementAppService signingElementAppService;
    private final OperationLogPort operationLog;

    public SubmitLoiApplicationService(LoiApplicationRepository loiRepository,
                                       PreApplicationRepository preApplicationRepository,
                                       SigningElementAppService signingElementAppService,
                                       OperationLogPort operationLog) {
        this.loiRepository = loiRepository;
        this.preApplicationRepository = preApplicationRepository;
        this.signingElementAppService = signingElementAppService;
        this.operationLog = operationLog;
    }

    @Transactional
    public LoiApplyId submit(SubmitLoiApplicationRequestDTO req) {
        // 入站必填校验（网银/直连报文，入站边界即校验点）：
        // 保证金账号缺失会导致受理时 NPE 且单据永久卡死 SUBMITTED（无补录动作），必须入口拦截。
        if (blank(req.getMarginAccountNo())) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "保证金账号不能为空（网银预开后随报文传入）");
        }
        if (blank(req.getCustomerNo())) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "客户号不能为空");
        }
        if (blank(req.getGuaranteeType())) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "保函类型不能为空");
        }
        try {
            Channel.valueOf(req.getChannel());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "未知渠道：" + req.getChannel());
        }
        if (!signingElementAppService.exists(req.getSigningElementNo())) {
            throw new BusinessException(ErrorCode.SIGNING_ELEMENT_MISSING,
                    "签约要素不存在：" + req.getSigningElementNo());
        }

        LoiApplyId id = LoiApplyId.next();
        if (req.getPreApplyNo() != null && !req.getPreApplyNo().trim().isEmpty()) {
            PreApplicationDO pre = preApplicationRepository.findById(PreApplyId.of(req.getPreApplyNo()))
                    .orElseThrow(() -> new BusinessException(ErrorCode.DATA_NOT_FOUND,
                            "预申请不存在：" + req.getPreApplyNo()));
            if (!pre.getCustomer().getCustomerNo().equals(req.getCustomerNo())) {
                throw new BusinessException(ErrorCode.CUSTOMER_MISMATCH,
                        "正式申请客户与预申请不一致：" + req.getCustomerNo());
            }
            pre.markUsed(id.getValue()); // guard：仅已确认可被使用
            preApplicationRepository.save(pre);
        }

        LoiApplicationDO loi = LoiApplicationDO.submit(id,
                new CustomerInfo(req.getCustomerNo(), req.getCustomerName()),
                Money.of(req.getAmount(), req.getCurrency()),
                DateRange.of(LocalDate.parse(req.getStartDate()), LocalDate.parse(req.getEndDate())),
                req.getGuaranteeType(), Channel.valueOf(req.getChannel()),
                new SigningElementRef(req.getSigningElementNo()),
                new MarginAccountRef(req.getMarginAccountNo()),
                emptyToNull(req.getPreApplyNo()));
        loiRepository.save(loi);
        operationLog.record(Operator.system().getOperatorId(), Operator.system().getOperatorName(),
                "SUBMIT", id.getValue(), "渠道：" + req.getChannel());
        return id;
    }

    private String emptyToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s;
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
