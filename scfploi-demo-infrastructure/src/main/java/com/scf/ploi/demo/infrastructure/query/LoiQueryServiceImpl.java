package com.scf.ploi.demo.infrastructure.query;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.scf.ploi.demo.application.query.LoiQueryService;
import com.scf.ploi.demo.application.query.vo.ActionVO;
import com.scf.ploi.demo.application.query.vo.ApprovalInfoVO;
import com.scf.ploi.demo.application.query.vo.BasicInfoVO;
import com.scf.ploi.demo.application.query.vo.CreditInfoVO;
import com.scf.ploi.demo.application.query.vo.CreditLimitVO;
import com.scf.ploi.demo.application.query.vo.FlowItemVO;
import com.scf.ploi.demo.application.query.vo.GuarantyVO;
import com.scf.ploi.demo.application.query.vo.LoiDetailVO;
import com.scf.ploi.demo.application.query.vo.LoiListVO;
import com.scf.ploi.demo.application.query.vo.MasterContractVO;
import com.scf.ploi.demo.application.query.vo.PreApplyListVO;
import com.scf.ploi.demo.application.query.vo.RiskResultVO;
import com.scf.ploi.demo.domain.loi.model.ApplyAction;
import com.scf.ploi.demo.domain.loi.model.ApprovalFlowInfo;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.port.ApprovalSystemPort;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.loi.port.RiskSystemPort;
import com.scf.ploi.demo.infrastructure.persistence.LoiApplicationMapper;
import com.scf.ploi.demo.infrastructure.persistence.LoiApplicationPO;
import com.scf.ploi.demo.infrastructure.persistence.OperationLogMapper;
import com.scf.ploi.demo.infrastructure.persistence.OperationLogPO;
import com.scf.ploi.demo.infrastructure.persistence.PreApplicationMapper;
import com.scf.ploi.demo.infrastructure.persistence.PreApplicationPO;
import com.scf.ploi.general.application.SigningElementAppService;
import com.scf.ploi.general.application.SigningElementInfoVO;
import com.scf.ploi.general.infrastructure.mock.MarginPlatformCallStore;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 读模型实现：mapper 直查 + 外部系统查询拼装 8 区块，绝不加载聚合执行命令。
 */
@Service
public class LoiQueryServiceImpl implements LoiQueryService {

    private static final Map<ApplyAction, String> ACTION_PATHS = new HashMap<>();

    static {
        ACTION_PATHS.put(ApplyAction.ACCEPT, "POST /loi-applications/%s/accept");
        ACTION_PATHS.put(ApplyAction.CONFIRM_CREDIT_INFO, "PUT /loi-applications/%s/credit-info");
        ACTION_PATHS.put(ApplyAction.START_APPROVAL, "POST /loi-applications/%s/approval");
        ACTION_PATHS.put(ApplyAction.SEND_TO_WORKFLOW, "POST /loi-applications/%s/master-contract");
        ACTION_PATHS.put(ApplyAction.RESEND_TO_WORKFLOW, "POST /loi-applications/%s/master-contract/resend");
        ACTION_PATHS.put(ApplyAction.ROLLBACK, "POST /loi-applications/%s/rollback");
        ACTION_PATHS.put(ApplyAction.BOOK_AND_ISSUE, "POST /loi-applications/%s/book-issue");
    }

    private final LoiApplicationMapper loiMapper;
    private final OperationLogMapper operationLogMapper;
    private final PreApplicationMapper preApplicationMapper;
    private final RiskSystemPort riskSystem;
    private final ApprovalSystemPort approvalSystem;
    private final SigningElementAppService signingElementAppService;
    private final MarginPlatformCallStore marginPlatformCallStore;
    private final LoiApplicationRepository repository;

    public LoiQueryServiceImpl(LoiApplicationMapper loiMapper, OperationLogMapper operationLogMapper,
                               PreApplicationMapper preApplicationMapper, RiskSystemPort riskSystem,
                               ApprovalSystemPort approvalSystem,
                               SigningElementAppService signingElementAppService,
                               MarginPlatformCallStore marginPlatformCallStore,
                               LoiApplicationRepository repository) {
        this.loiMapper = loiMapper;
        this.operationLogMapper = operationLogMapper;
        this.preApplicationMapper = preApplicationMapper;
        this.riskSystem = riskSystem;
        this.approvalSystem = approvalSystem;
        this.signingElementAppService = signingElementAppService;
        this.marginPlatformCallStore = marginPlatformCallStore;
        this.repository = repository;
    }

    @Override
    public LoiDetailVO detail(String applyNo) {
        LoiApplicationPO po = loiMapper.selectOne(
                new QueryWrapper<LoiApplicationPO>().eq("apply_no", applyNo));
        if (po == null) {
            return null;
        }
        LoiDetailVO vo = new LoiDetailVO();
        vo.setBasic(basicOf(po));
        vo.setCreditInfo(creditInfoOf(po));
        vo.setMasterContract(masterContractOf(po));
        vo.setRiskResult(riskResultOf(applyNo));
        vo.setApproval(approvalOf(applyNo, po));
        vo.setFlows(flowsOf(applyNo, po));
        fillSigningSections(vo, po.getSigningElementNo());
        return vo;
    }

    @Override
    public List<LoiListVO> list() {
        return loiMapper.selectList(new QueryWrapper<LoiApplicationPO>()
                        .orderByDesc("create_time")).stream()
                .map(po -> {
                    LoiListVO vo = new LoiListVO();
                    vo.setApplyNo(po.getApplyNo());
                    vo.setStatus(po.getStatus());
                    vo.setCustomerName(po.getCustomerName());
                    vo.setAmount(po.getAmount());
                    vo.setCreateTime(po.getCreateTime());
                    return vo;
                }).collect(Collectors.toList());
    }

    @Override
    public List<ActionVO> actionsOf(String applyNo) {
        LoiApplicationDO loi = repository.findById(LoiApplyId.of(applyNo)).orElse(null);
        if (loi == null) {
            return new ArrayList<>();
        }
        return LoiApplicationDO.allowedActions(loi.getStatus()).stream()
                .map(a -> new ActionVO(a.name(), String.format(ACTION_PATHS.get(a), applyNo), "CUSTOMER_MANAGER"))
                .collect(Collectors.toList());
    }

    @Override
    public List<PreApplyListVO> preApplyList() {
        return preApplicationMapper.selectList(new QueryWrapper<>()).stream()
                .map(po -> {
                    PreApplyListVO vo = new PreApplyListVO();
                    vo.setPreApplyNo(po.getId());
                    vo.setChannelCode(po.getChannelCode());
                    vo.setChannelBizNo(po.getChannelBizNo());
                    vo.setCustomerName(po.getCustomerName());
                    vo.setStatus(po.getStatus());
                    return vo;
                }).collect(Collectors.toList());
    }

    private BasicInfoVO basicOf(LoiApplicationPO po) {
        BasicInfoVO vo = new BasicInfoVO();
        vo.setApplyNo(po.getApplyNo());
        vo.setStatus(po.getStatus());
        vo.setCustomerNo(po.getCustomerNo());
        vo.setCustomerName(po.getCustomerName());
        vo.setAmount(po.getAmount());
        vo.setCurrency(po.getCurrency());
        vo.setStartDate(po.getStartDate());
        vo.setEndDate(po.getEndDate());
        vo.setGuaranteeType(po.getGuaranteeType());
        vo.setChannel(po.getChannel());
        vo.setRemark(po.getRemark());
        return vo;
    }

    private CreditInfoVO creditInfoOf(LoiApplicationPO po) {
        CreditInfoVO vo = new CreditInfoVO();
        vo.setCreditUse(po.getCreditUse());
        vo.setRepaymentSource(po.getRepaymentSource());
        vo.setRemark(po.getCreditRemark());
        vo.setConfirmed(Boolean.TRUE.equals(po.getCreditConfirmed()));
        return vo;
    }

    private MasterContractVO masterContractOf(LoiApplicationPO po) {
        MasterContractVO vo = new MasterContractVO();
        vo.setContractNo(po.getMasterContractNo());
        return vo;
    }

    private RiskResultVO riskResultOf(String applyNo) {
        RiskResultVO vo = new RiskResultVO();
        RiskCheckResult r = riskSystem.queryResult(applyNo);
        if (r == null) {
            vo.setPassed(false);
            vo.setReasons(new ArrayList<>());
        } else {
            vo.setPassed(r.isPassed());
            vo.setReasons(r.getReasons());
        }
        return vo;
    }

    private ApprovalInfoVO approvalOf(String applyNo, LoiApplicationPO po) {
        ApprovalInfoVO vo = new ApprovalInfoVO();
        ApprovalFlowInfo flow = approvalSystem.queryFlow(applyNo, po.getApprovalFlowId());
        if (flow == null) {
            vo.setNodes(new ArrayList<>());
            return vo;
        }
        vo.setFlowId(flow.getFlowId());
        vo.setNodes(flow.getNodes().stream().map(n -> {
            ApprovalInfoVO.ApprovalNodeVO nv = new ApprovalInfoVO.ApprovalNodeVO();
            nv.setPostName(n.getPostName());
            nv.setStatus(n.getStatus().name());
            nv.setOpinion(n.getOpinion());
            nv.setOperatedBy(n.getOperatedBy());
            return nv;
        }).collect(Collectors.toList()));
        return vo;
    }

    private List<FlowItemVO> flowsOf(String applyNo, LoiApplicationPO po) {
        List<FlowItemVO> flows = new ArrayList<>();
        for (OperationLogPO log : operationLogMapper.selectList(new QueryWrapper<OperationLogPO>()
                .eq("target_no", applyNo).orderByDesc("create_time"))) {
            flows.add(new FlowItemVO(log.getCreateTime(), log.getAction(),
                    log.getOperatorName(), log.getTargetNo(), log.getRemark()));
        }
        if (po.getMarginAccountNo() != null) {
            for (MarginPlatformCallStore.Call call : marginPlatformCallStore.getCalls()) {
                if (po.getMarginAccountNo().equals(call.getAccountNo())) {
                    flows.add(new FlowItemVO(call.getTime(), call.getAction(),
                            "账户中台", call.getAccountNo(), null));
                }
            }
        }
        return flows;
    }

    private void fillSigningSections(LoiDetailVO vo, String signingElementNo) {
        CreditLimitVO credit = new CreditLimitVO();
        GuarantyVO guaranty = new GuarantyVO();
        if (signingElementNo != null) {
            try {
                SigningElementInfoVO info = signingElementAppService.detail(signingElementNo);
                credit.setSigningElementNo(info.getSigningElementNo());
                credit.setCreditLimit(info.getCreditLimit());
                guaranty.setOrgNo(info.getOrgNo());
                guaranty.setSubjectNo(info.getSubjectNo());
            } catch (RuntimeException ignored) {
                // 签约要素缺失时区块留空（查询侧不抛错）
            }
        }
        vo.setCreditLimit(credit);
        vo.setGuaranty(guaranty);
    }
}
