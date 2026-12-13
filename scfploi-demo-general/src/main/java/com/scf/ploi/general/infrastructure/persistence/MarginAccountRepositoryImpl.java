package com.scf.ploi.general.infrastructure.persistence;

import com.scf.ploi.general.domain.model.MarginAccountDO;
import com.scf.ploi.general.domain.model.MarginAccountStatus;
import com.scf.ploi.general.domain.port.MarginAccountRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 保证金账户仓储实现（general 共享上下文）。
 * <p>
 * 账号即主键；回灌走 {@link MarginAccountDO#rehydrate}。
 * 本聚合状态只前进（预开→开户→入金）、无字段置空语义，故更新分支可用 updateById
 * （与开立申请/预申请的全列 set 做法不同——那里有清 flowId/reviewReason 的置空需求）。
 */
@Repository
public class MarginAccountRepositoryImpl implements MarginAccountRepository {

    private final MarginAccountMapper mapper;

    public MarginAccountRepositoryImpl(MarginAccountMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<MarginAccountDO> findById(String accountNo) {
        MarginAccountPO po = mapper.selectById(accountNo);
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(MarginAccountDO.rehydrate(po.getAccountNo(), po.getCustomerName(),
                MarginAccountStatus.valueOf(po.getStatus()), po.getDepositAmount(), po.getCurrency()));
    }

    @Override
    public void save(MarginAccountDO account) {
        MarginAccountPO po = new MarginAccountPO();
        po.setAccountNo(account.getAccountNo());
        po.setCustomerName(account.getCustomerName());
        po.setStatus(account.getStatus().name());
        po.setDepositAmount(account.getDepositAmount());
        po.setCurrency(account.getCurrency());
        if (mapper.selectById(po.getAccountNo()) == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
    }
}
