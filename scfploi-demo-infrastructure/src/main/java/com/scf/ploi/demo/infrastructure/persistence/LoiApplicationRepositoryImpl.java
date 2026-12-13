package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 开立申请仓储实现（MyBatis-Plus）。
 * <p>
 * 聚合与 PO 的翻译全部集中在本类：值对象平铺为列、回灌走 {@link LoiApplicationDO#rehydrate}
 * （恢复路径，不破坏状态封装）。更新分支全列显式 set（见 {@link #save} 注释）。
 */
@Repository
public class LoiApplicationRepositoryImpl implements LoiApplicationRepository {

    private final LoiApplicationMapper mapper;

    public LoiApplicationRepositoryImpl(LoiApplicationMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<LoiApplicationDO> findById(LoiApplyId id) {
        LoiApplicationPO po = selectByApplyNo(id.getValue());
        return Optional.ofNullable(po).map(this::toDomain);
    }

    /**
     * 全量覆盖式保存：按 applyNo 判存在，插入或全列更新。
     * <p>
     * 不能用 updateById：MP 默认跳过 null 字段，聚合"置空"语义（退回清 approvalFlowId、
     * 回滚清 flowId、清 remark）会不落库，导致下一轮审批/作业被幂等检查误判。
     * 故更新分支用 UpdateWrapper 全列显式 set（含 null），保证聚合态与库完全一致。
     */
    @Override
    public void save(LoiApplicationDO a) {
        LoiApplicationPO existing = selectByApplyNo(a.getId().getValue());
        LoiApplicationPO po = toPo(a);
        if (existing == null) {
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateTime(LocalDateTime.now());
            mapper.insert(po);
        } else {
            // updateById 默认跳过 null 字段——聚合清空 flowId/remark 等必须真正写库，故全列显式 set
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<LoiApplicationPO> uw =
                    new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<>();
            uw.eq("apply_no", a.getId().getValue())
                    .set("status", po.getStatus())
                    .set("customer_no", po.getCustomerNo())
                    .set("customer_name", po.getCustomerName())
                    .set("amount", po.getAmount())
                    .set("currency", po.getCurrency())
                    .set("start_date", po.getStartDate())
                    .set("end_date", po.getEndDate())
                    .set("guarantee_type", po.getGuaranteeType())
                    .set("channel", po.getChannel())
                    .set("signing_element_no", po.getSigningElementNo())
                    .set("margin_account_no", po.getMarginAccountNo())
                    .set("pre_apply_no", po.getPreApplyNo())
                    .set("master_contract_no", po.getMasterContractNo())
                    .set("approval_round", po.getApprovalRound())
                    .set("approval_flow_id", po.getApprovalFlowId())
                    .set("job_request_id", po.getJobRequestId())
                    .set("job_submitted", po.getJobSubmitted())
                    .set("remark", po.getRemark())
                    .set("credit_use", po.getCreditUse())
                    .set("repayment_source", po.getRepaymentSource())
                    .set("credit_remark", po.getCreditRemark())
                    .set("credit_confirmed", po.getCreditConfirmed())
                    .set("update_time", LocalDateTime.now());
            mapper.update(null, uw);
        }
    }

    /** 定时任务查询：只按状态取聚合（MC_GENERATING 的主合同检查）。 */
    @Override
    public List<LoiApplicationDO> findByStatus(ApplyStatus status) {
        return mapper.selectList(new QueryWrapper<LoiApplicationPO>().eq("status", status.name()))
                .stream().map(this::toDomain).collect(Collectors.toList());
    }

    /** 业务号唯一索引查单条（apply_no 建了 uk_apply_no）。 */
    private LoiApplicationPO selectByApplyNo(String applyNo) {
        return mapper.selectOne(new QueryWrapper<LoiApplicationPO>().eq("apply_no", applyNo));
    }

    /** 聚合 → PO：值对象平铺为列；跨上下文引用只落编号；creditInfo 为 null 时落 null。 */
    private LoiApplicationPO toPo(LoiApplicationDO a) {
        LoiApplicationPO po = new LoiApplicationPO();
        po.setApplyNo(a.getId().getValue());
        po.setStatus(a.getStatus().name());
        po.setCustomerNo(a.getCustomer().getCustomerNo());
        po.setCustomerName(a.getCustomer().getCustomerName());
        po.setAmount(a.getAmount().getAmount());
        po.setCurrency(a.getAmount().getCurrency());
        po.setStartDate(a.getPeriod().getStart());
        po.setEndDate(a.getPeriod().getEnd());
        po.setGuaranteeType(a.getGuaranteeType());
        po.setChannel(a.getChannel().name());
        po.setSigningElementNo(a.getSigningElement() == null ? null : a.getSigningElement().getSigningElementNo());
        po.setMarginAccountNo(a.getMarginAccount() == null ? null : a.getMarginAccount().getAccountNo());
        po.setPreApplyNo(a.getPreApplyNo());
        po.setMasterContractNo(a.getMasterContractNo());
        po.setApprovalRound(a.getApprovalRound());
        po.setApprovalFlowId(a.getApprovalFlowId());
        po.setJobRequestId(a.getJobRequestId());
        po.setJobSubmitted(a.isJobSubmitted());
        po.setRemark(a.getRemark());
        po.setCreditUse(a.getCreditInfo() == null ? null : a.getCreditInfo().getCreditUse());
        po.setRepaymentSource(a.getCreditInfo() == null ? null : a.getCreditInfo().getRepaymentSource());
        po.setCreditRemark(a.getCreditInfo() == null ? null : a.getCreditInfo().getRemark());
        po.setCreditConfirmed(a.isCreditInfoConfirmed());
        return po;
    }

    /** PO → 聚合：只经 rehydrate 回灌（恢复路径），不直接 new 聚合破坏状态封装。 */
    private LoiApplicationDO toDomain(LoiApplicationPO po) {
        return LoiApplicationDO.rehydrate(po.getApplyNo(), po.getStatus(), po.getCustomerNo(),
                po.getCustomerName(), po.getAmount().toPlainString(), po.getCurrency(),
                po.getStartDate(), po.getEndDate(), po.getGuaranteeType(), po.getChannel(),
                po.getSigningElementNo(), po.getMarginAccountNo(), po.getPreApplyNo(),
                po.getMasterContractNo(), po.getApprovalRound() == null ? 0 : po.getApprovalRound(),
                po.getApprovalFlowId(), po.getJobRequestId(), Boolean.TRUE.equals(po.getJobSubmitted()),
                po.getRemark(),
                po.getCreditUse(), po.getRepaymentSource(), po.getCreditRemark(),
                Boolean.TRUE.equals(po.getCreditConfirmed()));
    }
}
