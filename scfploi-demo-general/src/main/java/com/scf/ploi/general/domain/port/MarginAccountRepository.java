package com.scf.ploi.general.domain.port;

import com.scf.ploi.general.domain.model.MarginAccountDO;

import java.util.Optional;

public interface MarginAccountRepository {

    Optional<MarginAccountDO> findById(String accountNo);

    void save(MarginAccountDO account);
}
