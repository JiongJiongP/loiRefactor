package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import com.scf.ploi.demo.domain.shared.Attachment;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class PreApplicationRepositoryImpl implements PreApplicationRepository {

    private final PreApplicationMapper mapper;

    public PreApplicationRepositoryImpl(PreApplicationMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<PreApplicationDO> findById(PreApplyId id) {
        PreApplicationPO po = selectByIdValue(id.getValue());
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<PreApplicationDO> findByChannelBizNo(String channelCode, String channelBizNo) {
        PreApplicationPO po = mapper.selectOne(new QueryWrapper<PreApplicationPO>()
                .eq("channel_code", channelCode).eq("channel_biz_no", channelBizNo));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public void save(PreApplicationDO p) {
        PreApplicationPO existing = selectByIdValue(p.getId().getValue());
        PreApplicationPO po = toPo(p);
        if (existing == null) {
            mapper.insert(po);
        } else {
            // updateById 默认跳过 null 字段——聚合清空 reviewReason 等必须真正写库，故全列显式 set
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<PreApplicationPO> uw =
                    new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<>();
            uw.eq("id", p.getId().getValue())
                    .set("channel_code", po.getChannelCode())
                    .set("channel_biz_no", po.getChannelBizNo())
                    .set("customer_no", po.getCustomerNo())
                    .set("customer_name", po.getCustomerName())
                    .set("amount", po.getAmount())
                    .set("currency", po.getCurrency())
                    .set("start_date", po.getStartDate())
                    .set("end_date", po.getEndDate())
                    .set("guarantee_type", po.getGuaranteeType())
                    .set("attachments", po.getAttachments())
                    .set("signing_element_no", po.getSigningElementNo())
                    .set("status", po.getStatus())
                    .set("used_by_apply_no", po.getUsedByApplyNo())
                    .set("review_reason", po.getReviewReason());
            mapper.update(null, uw);
        }
    }

    private PreApplicationPO selectByIdValue(String idValue) {
        return mapper.selectById(idValue);
    }

    private PreApplicationPO toPo(PreApplicationDO p) {
        PreApplicationPO po = new PreApplicationPO();
        po.setId(p.getId().getValue());
        po.setChannelCode(p.getChannelCode());
        po.setChannelBizNo(p.getChannelBizNo());
        po.setCustomerNo(p.getCustomer().getCustomerNo());
        po.setCustomerName(p.getCustomer().getCustomerName());
        po.setAmount(p.getAmount().getAmount());
        po.setCurrency(p.getAmount().getCurrency());
        po.setStartDate(p.getPeriod().getStart());
        po.setEndDate(p.getPeriod().getEnd());
        po.setGuaranteeType(p.getGuaranteeType());
        po.setAttachments(p.getAttachments().stream()
                .map(a -> a.getFileName() + "|" + a.getFileUrl()).collect(Collectors.joining(",")));
        po.setSigningElementNo(p.getSigningElementNo());
        po.setStatus(p.getStatus().name());
        po.setUsedByApplyNo(p.getUsedByApplyNo());
        po.setReviewReason(p.getReviewReason());
        return po;
    }

    private PreApplicationDO toDomain(PreApplicationPO po) {
        List<Attachment> attachments = new ArrayList<>();
        if (po.getAttachments() != null && !po.getAttachments().isEmpty()) {
            attachments = Arrays.stream(po.getAttachments().split(","))
                    .map(s -> s.split("\\|", 2))
                    .map(parts -> new Attachment(parts[0], parts.length > 1 ? parts[1] : ""))
                    .collect(Collectors.toList());
        }
        return PreApplicationDO.rehydrate(po.getId(),
                po.getChannelCode(), po.getChannelBizNo(), po.getCustomerNo(), po.getCustomerName(),
                po.getAmount().toPlainString(), po.getCurrency(), po.getStartDate(), po.getEndDate(),
                po.getGuaranteeType(), attachments, po.getSigningElementNo(), po.getStatus(),
                po.getUsedByApplyNo(), po.getReviewReason());
    }
}
