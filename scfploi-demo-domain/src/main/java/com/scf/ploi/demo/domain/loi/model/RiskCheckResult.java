package com.scf.ploi.demo.domain.loi.model;

import lombok.Value;

import java.util.Arrays;
import java.util.List;

/**
 * 风控检查结果（受理 guard 依据；不通过→受理报错，状态不动）。
 */
@Value
public class RiskCheckResult {

    boolean passed;
    List<String> reasons;

    public static RiskCheckResult pass() {
        return new RiskCheckResult(true, java.util.Collections.emptyList());
    }

    public static RiskCheckResult fail(String... reasons) {
        return new RiskCheckResult(false, Arrays.asList(reasons));
    }
}
