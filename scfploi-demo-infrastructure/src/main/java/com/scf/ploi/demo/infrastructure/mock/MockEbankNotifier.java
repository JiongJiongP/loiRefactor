package com.scf.ploi.demo.infrastructure.mock;

import com.scf.ploi.demo.domain.loi.port.EbankNotifierPort;
import org.springframework.stereotype.Component;

/**
 * 网银通知 mock：开立成功通知（唯一对外通知）。
 */
@Component
public class MockEbankNotifier implements EbankNotifierPort {

    private final EbankNotifyStore store;

    public MockEbankNotifier(EbankNotifyStore store) {
        this.store = store;
    }

    @Override
    public void notifyIssued(String applyNo) {
        store.record(applyNo);
    }
}
