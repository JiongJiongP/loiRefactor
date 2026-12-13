package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.util.List;

/**
 * 详情页"风控结果"区块：受理时风控系统检查的结论与原因（经 RiskSystemPort 查询）。
 */
@Data
public class RiskResultVO {

    private boolean passed;
    private List<String> reasons;
}
