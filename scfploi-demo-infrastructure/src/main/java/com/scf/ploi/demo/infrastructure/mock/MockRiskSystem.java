package com.scf.ploi.demo.infrastructure.mock;

import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.port.RiskSystemPort;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 风控系统 mock：可配置通过/不通过（demo.risk.pass），存储检查结果供详情页风控结果页签查询。
 */
@Component
public class MockRiskSystem implements RiskSystemPort {

    private final Map<String, RiskCheckResult> results = new ConcurrentHashMap<>();

    @Value("${demo.risk.pass:true}")
    private boolean pass;

    @Override
    public RiskCheckResult check(String applyNo, CustomerInfo customer) {
        RiskCheckResult r = pass ? RiskCheckResult.pass() : RiskCheckResult.fail("命中黑名单（mock）");
        results.put(applyNo, r);
        return r;
    }

    @Override
    public RiskCheckResult queryResult(String applyNo) {
        return results.get(applyNo);
    }

    /** 演示/测试钩子：切换风控通过与否（受理报错分支演示）。 */
    public void setPass(boolean pass) {
        this.pass = pass;
    }
}
