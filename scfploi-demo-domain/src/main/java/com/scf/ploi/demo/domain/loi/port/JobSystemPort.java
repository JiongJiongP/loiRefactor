package com.scf.ploi.demo.domain.loi.port;

import com.scf.ploi.demo.domain.loi.model.JobQueryResult;

/**
 * 作业系统防腐层端口：发起主合同生成 + 定时任务查询结果。
 */
public interface JobSystemPort {

    /** 幂等键：jobRequestId。 */
    void submit(String applyNo, String jobRequestId);

    JobQueryResult queryStatus(String applyNo, String jobRequestId);
}
