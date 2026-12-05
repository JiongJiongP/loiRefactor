package com.scf.ploi.demo.adapter.scheduler;

import com.scf.ploi.demo.application.loi.CheckMasterContractService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 主合同状态检查定时任务：**只触发用例**，能否迁移、迁到哪由聚合状态机决定（设计文档 §11）。
 */
@Component
public class CheckMasterContractJob {

    private final CheckMasterContractService service;

    public CheckMasterContractJob(CheckMasterContractService service) {
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${demo.job.check-interval-ms:30000}")
    public void run() {
        service.checkAll();
    }
}
