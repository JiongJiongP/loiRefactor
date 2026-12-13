package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.port.PreApplicationRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** 预申请仓储。使用 MyBatis-Plus 查询和保存记录，聚合转换交给 {@link PreApplicationConverter}。 */
@Repository
public class PreApplicationRepositoryImpl implements PreApplicationRepository {

    private final PreApplicationMapper mapper;
    private final PreApplicationConverter converter;

    /** 注入数据库访问接口和预申请持久化转换器。 */
    public PreApplicationRepositoryImpl(PreApplicationMapper mapper, PreApplicationConverter converter) {
        this.mapper = mapper;
        this.converter = converter;
    }

    /** 按银行预申请号查找并恢复聚合，供审核和正式申请使用。 */
    @Override
    public Optional<PreApplicationDO> findById(PreApplyId id) {
        PreApplicationPO po = mapper.selectById(id.getValue());
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    /** 幂等检查查询：渠道编码 + 渠道业务流水号唯一定位一笔预申请（三板斧标准层第一步）。 */
    @Override
    public Optional<PreApplicationDO> findByChannelBizNo(String channelCode, String channelBizNo) {
        PreApplicationPO po = mapper.selectOne(new QueryWrapper<PreApplicationPO>()
                .eq("channel_code", channelCode).eq("channel_biz_no", channelBizNo));
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    /**
     * 全量覆盖式保存：业务号即主键，按存在与否插入或全列更新。
     * <p>
     * 重推会清空 reviewReason（置 null），updateById 默认跳过 null 字段会导致旧驳回原因
     * 残留，故更新分支全列显式 set（含 null）。
     */
    @Override
    public void save(PreApplicationDO p) {
        PreApplicationPO existing = mapper.selectById(p.getId().getValue());
        PreApplicationPO po = converter.toPo(p);
        if (existing == null) {
            mapper.insert(po);
        } else {
            // updateById 默认跳过 null 字段——聚合清空 reviewReason 等必须真正写库，故全列显式 set
            UpdateWrapper<PreApplicationPO> uw = new UpdateWrapper<>();
            uw.eq("id", p.getId().getValue())
                    .set("channel_code", po.getChannelCode())
                    .set("channel_biz_no", po.getChannelBizNo())
                    .set("application_time", po.getApplicationTime())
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
}
