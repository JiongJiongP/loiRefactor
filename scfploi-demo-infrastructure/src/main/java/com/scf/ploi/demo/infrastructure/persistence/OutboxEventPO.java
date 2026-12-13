package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 领域事件发件箱（与业务数据同事务落表，后台调度投递，失败指数退避重试）。
 */
@Data
@TableName("t_domain_event_outbox")
public class OutboxEventPO {

    /** 行 ID 即投递去重键（同一条事件重投不重复执行副作用） */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 事件类全限定名，投递时 Class.forName 反序列化 */
    private String eventType;
    /** 事件 JSON */
    private String payload;
    /**
     * NEW（待投递/待重试）→ PROCESSING（投递中，认领态，防并发重复投递）
     * → SUCCESS / 失败退回 NEW（指数退避）/ DEAD（满 5 次人工介入）
     */
    private String status;
    private Integer retryCount;
    /** 下次可投递时间（失败后指数退避 2^retry × 基础秒数） */
    private LocalDateTime nextRetryTime;
    private String lastError;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
