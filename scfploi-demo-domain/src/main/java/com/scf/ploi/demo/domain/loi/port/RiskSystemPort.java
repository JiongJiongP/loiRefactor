package com.scf.ploi.demo.domain.loi.port;

import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.shared.CustomerInfo;

/**
 * 风控系统防腐层端口（受理前检查 + 详情页风控结果页签查询）。
 */
public interface RiskSystemPort {

    RiskCheckResult check(String applyNo, CustomerInfo customer);

    RiskCheckResult queryResult(String applyNo);
}
