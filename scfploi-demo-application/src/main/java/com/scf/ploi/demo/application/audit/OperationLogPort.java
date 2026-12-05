package com.scf.ploi.demo.application.audit;

/**
 * 操作审计端口（用例模板第 6 步同事务写入；支撑详情页"流水信息"页签）。
 */
public interface OperationLogPort {

    void record(String operatorId, String operatorName, String action, String targetNo, String remark);
}
