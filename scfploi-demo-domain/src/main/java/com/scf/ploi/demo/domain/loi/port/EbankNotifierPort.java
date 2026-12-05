package com.scf.ploi.demo.domain.loi.port;

/**
 * 网银通知防腐层端口：唯一的对外通知（开立成功，业务确认）。
 */
public interface EbankNotifierPort {

    void notifyIssued(String applyNo);
}
