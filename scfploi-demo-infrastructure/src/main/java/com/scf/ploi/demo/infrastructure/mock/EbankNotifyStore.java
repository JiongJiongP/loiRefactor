package com.scf.ploi.demo.infrastructure.mock;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * mock 网银通知记录（唯一的对外通知；测试与演示验证用）。
 */
@Component
public class EbankNotifyStore {

    private final Set<String> issuedApplyNos = Collections.synchronizedSet(new LinkedHashSet<>());

    public void record(String applyNo) {
        issuedApplyNos.add(applyNo);
    }

    public boolean contains(String applyNo) {
        return issuedApplyNos.contains(applyNo);
    }

    public List<String> all() {
        synchronized (issuedApplyNos) {
            return new ArrayList<>(issuedApplyNos);
        }
    }
}
