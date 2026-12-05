package com.scf.ploi.demo.domain.loi.model;

import lombok.Value;

/**
 * 作业系统查询结果。
 */
@Value
public class JobQueryResult {

    JobStatus status;
    /** 成功时回填的主合同号 */
    String contractNo;
    /** 失败原因 */
    String reason;

    public static JobQueryResult processing() {
        return new JobQueryResult(JobStatus.PROCESSING, null, null);
    }

    public static JobQueryResult success(String contractNo) {
        return new JobQueryResult(JobStatus.SUCCESS, contractNo, null);
    }

    public static JobQueryResult failed(String reason) {
        return new JobQueryResult(JobStatus.FAILED, null, reason);
    }
}
