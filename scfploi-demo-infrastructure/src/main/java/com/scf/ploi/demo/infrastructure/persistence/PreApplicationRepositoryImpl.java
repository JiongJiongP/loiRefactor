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

/**
 * 预申请仓储实现（MyBatis-Plus）。
 * <p>
 * 幂等键 channelCode + channelBizNo 有库级唯一索引（uk_channel_biz），
 * 查询走 {@link #findByChannelBizNo}；聚合与 PO 翻译集中在本类，回灌走
 * {@link PreApplicationDO#rehydrate}。更新分支全列显式 set（见 {@link #save}）。
 */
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

    /** 幂等检查查询：渠道编码 + 渠道业务流水号唯一定位一笔预申请（三板斧标准层第一步）。 */
    @Override
    public Optional<PreApplicationDO> findByChannelBizNo(String channelCode, String channelBizNo) {
        PreApplicationPO po = mapper.selectOne(new QueryWrapper<PreApplicationPO>()
                .eq("channel_code", channelCode).eq("channel_biz_no", channelBizNo));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    /**
     * 全量覆盖式保存：业务号即主键，按存在与否插入或全列更新。
     * <p>
     * 重推会清空 reviewReason（置 null），updateById 默认跳过 null 字段会导致旧驳回原因
     * 残留，故更新分支全列显式 set（含 null）。
     */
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

    /**
     * 聚合 → PO。附件清单序列化为逗号分隔的 "fileName|fileUrl" 串——
     * 注意：文件名/URL 含逗号或竖线会被截断（DEMO 简化，生产建议建子表或 JSON 列）。
     * 序列化超 VARCHAR(2000) 直接报错，不产生裸持久化异常。
     */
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
        String attachments = p.getAttachments().stream()
                .map(a -> a.getFileName() + "|" + a.getFileUrl()).collect(Collectors.joining(","));
        if (attachments.length() > 2000) {
            throw new com.scf.ploi.demo.domain.shared.BusinessException(
                    com.scf.ploi.demo.domain.shared.ErrorCode.INVALID_PARAM,
                    "附件清单序列化超过 2000 字符");
        }
        po.setAttachments(attachments);
        po.setSigningElementNo(p.getSigningElementNo());
        po.setStatus(p.getStatus().name());
        po.setUsedByApplyNo(p.getUsedByApplyNo());
        po.setReviewReason(p.getReviewReason());
        return po;
    }

    /** PO → 聚合：反序列化附件串、经 rehydrate 回灌（恢复路径，不破坏状态封装）。 */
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
