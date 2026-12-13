package com.scf.ploi.general.infrastructure.mock;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * mock 账户中台的调用流水存储（详情页"流水信息"页签、测试断言与幂等重放判断使用）。
 */
@Component
public class MarginPlatformCallStore {

    @Data
    @AllArgsConstructor
    public static class Call {
        private String action;
        private String accountNo;
        /** 调用方业务键（幂等键组成部分：账号 + bizKey + 动作） */
        private String bizKey;
        private LocalDateTime time;
    }

    private final List<Call> calls = new ArrayList<>();

    public synchronized void record(String action, String accountNo, String bizKey) {
        calls.add(new Call(action, accountNo, bizKey, LocalDateTime.now()));
    }

    /** 幂等判断：该 账号+bizKey+动作 是否已成功执行过。 */
    public synchronized boolean contains(String action, String accountNo, String bizKey) {
        return calls.stream().anyMatch(c -> c.getAction().equals(action)
                && c.getAccountNo().equals(accountNo)
                && c.getBizKey().equals(bizKey));
    }

    public synchronized List<Call> getCalls() {
        return Collections.unmodifiableList(new ArrayList<>(calls));
    }
}
