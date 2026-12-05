package com.scf.ploi.demo.infrastructure.mock;

import com.scf.ploi.demo.domain.loi.model.JobQueryResult;
import com.scf.ploi.demo.domain.loi.port.JobSystemPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 作业系统 mock：submit 后按 demo.job.delay-ms 延迟，按 demo.job.result（success/fail）置终态；
 * delay-ms<=0 同步完成。queryStatus 供定时任务用例查询。
 */
@Component
public class MockJobSystem implements JobSystemPort {

    private final Map<String, JobQueryResult> statuses = new ConcurrentHashMap<>();

    @Value("${demo.job.delay-ms:3000}")
    private long delayMs;

    @Value("${demo.job.result:success}")
    private String result;

    @Override
    public void submit(String applyNo, String jobRequestId) {
        statuses.put(jobRequestId, JobQueryResult.processing());
        Runnable finish = () -> statuses.put(jobRequestId,
                "fail".equalsIgnoreCase(result)
                        ? JobQueryResult.failed("作业生成失败（mock）")
                        : JobQueryResult.success("MC-" + jobRequestId));
        if (delayMs <= 0) {
            finish.run();
        } else {
            new Thread(() -> {
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                finish.run();
            }).start();
        }
    }

    @Override
    public JobQueryResult queryStatus(String applyNo, String jobRequestId) {
        return statuses.getOrDefault(jobRequestId, JobQueryResult.processing());
    }

    /** 演示/测试钩子：切换作业生成成功/失败（失败→重发分支演示）。 */
    public void setResult(String result) {
        this.result = result;
    }
}
