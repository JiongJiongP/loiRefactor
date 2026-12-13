package com.scf.ploi.demo.application.loi;

import com.scf.ploi.demo.application.audit.OperationLogPort;
import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.JobQueryResult;
import com.scf.ploi.demo.domain.loi.model.JobStatus;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.port.JobSystemPort;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.shared.Operator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 主合同状态检查用例（定时任务只触发用例，状态迁移由聚合决定）：
 * 只处理 MC_GENERATING；查到成功 → MC_READY，查到失败 → MC_FAILED（此后不再被本用例触碰，只能重发或回滚）。
 * <p>
 * 单笔隔离：某笔作业系统查询异常/返回空只跳过该笔（下轮再查），
 * 不得让一条坏记录拖垮整批检查。生产量大时建议按批拆事务（实施指南）。
 */
@Component
public class CheckMasterContractService {

    private static final Logger log = LoggerFactory.getLogger(CheckMasterContractService.class);

    private final LoiApplicationRepository repository;
    private final JobSystemPort jobSystem;
    private final OperationLogPort operationLog;

    public CheckMasterContractService(LoiApplicationRepository repository, JobSystemPort jobSystem,
                                      OperationLogPort operationLog) {
        this.repository = repository;
        this.jobSystem = jobSystem;
        this.operationLog = operationLog;
    }

    @Transactional
    public int checkAll() {
        List<LoiApplicationDO> pending = repository.findByStatus(ApplyStatus.MC_GENERATING);
        for (LoiApplicationDO loi : pending) {
            check(loi);
        }
        return pending.size();
    }

    private void check(LoiApplicationDO loi) {
        JobQueryResult result;
        try {
            result = jobSystem.queryStatus(loi.getId().getValue(), loi.getJobRequestId());
        } catch (RuntimeException e) {
            log.warn("作业系统查询异常，本笔跳过下轮再查：{}，原因：{}",
                    loi.getId().getValue(), e.getMessage());
            return;
        }
        if (result == null || result.getStatus() == null) {
            log.warn("作业系统查询返回空，本笔跳过下轮再查：{}", loi.getId().getValue());
            return;
        }
        if (result.getStatus() == JobStatus.PROCESSING) {
            return;
        }
        if (result.getStatus() == JobStatus.SUCCESS) {
            loi.onMasterContractGenerated(result.getContractNo());
        } else {
            loi.onMasterContractFailed(result.getReason());
        }
        repository.save(loi);
        operationLog.record(Operator.system().getOperatorId(), Operator.system().getOperatorName(),
                "CHECK_CONTRACT_" + result.getStatus().name(), loi.getId().getValue(), result.getReason());
    }
}
