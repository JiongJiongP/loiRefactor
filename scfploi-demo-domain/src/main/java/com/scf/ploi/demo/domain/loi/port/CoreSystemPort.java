package com.scf.ploi.demo.domain.loi.port;

import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.Money;

/**
 * 核心系统防腐层端口：下柜放款（主合同下柜 + 保函开立）。
 */
public interface CoreSystemPort {

    void bookAndIssue(String applyNo, Money amount, String masterContractNo,
                      CustomerInfo customer, MarginAccountRef marginAccount);
}
