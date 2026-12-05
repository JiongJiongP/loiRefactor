package com.scf.ploi.general.infrastructure.mock;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * mock 账户中台的调用流水存储（详情页"流水信息"页签与测试断言使用）。
 */
@Component
public class MarginPlatformCallStore {

    @Data
    @AllArgsConstructor
    public static class Call {
        private String action;
        private String accountNo;
        private LocalDateTime time;
    }

    private final List<Call> calls = new ArrayList<>();

    public synchronized void record(String action, String accountNo) {
        calls.add(new Call(action, accountNo, LocalDateTime.now()));
    }

    public synchronized List<Call> getCalls() {
        return Collections.unmodifiableList(new ArrayList<>(calls));
    }
}
