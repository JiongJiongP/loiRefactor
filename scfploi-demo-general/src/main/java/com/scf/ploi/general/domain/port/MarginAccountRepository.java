package com.scf.ploi.general.domain.port;

import com.scf.ploi.general.domain.model.MarginAccountDO;

import java.util.Optional;

/**
 * 保证金账户仓储端口（general 共享上下文）。
 * 状态只前进（预开→开户→入金）、无置空语义，普通更新即可。
 */
public interface MarginAccountRepository {

    Optional<MarginAccountDO> findById(String accountNo);

    void save(MarginAccountDO account);
}
