package com.scf.ploi.demo.infrastructure.mock;

import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.port.CoreSystemPort;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import com.scf.ploi.demo.domain.shared.Money;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 核心系统 mock：可配置失败（demo.core.fail=true 演示下柜失败→审核回滚入口）。
 */
@Component
public class MockCoreSystem implements CoreSystemPort {

    @Value("${demo.core.fail:false}")
    private boolean fail;

    @Override
    public void bookAndIssue(String applyNo, Money amount, String masterContractNo,
                             CustomerInfo customer, MarginAccountRef marginAccount) {
        if (fail) {
            throw new BusinessException(ErrorCode.CORE_BOOK_FAILED, "核心下柜失败（mock）：" + applyNo);
        }
    }
}
