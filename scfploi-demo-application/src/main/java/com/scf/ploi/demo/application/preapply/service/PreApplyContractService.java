package com.scf.ploi.demo.application.preapply.service;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 基础交易合同处理服务，供A、C渠道复用。 */
@Slf4j
@Service
public class PreApplyContractService {

    /** 查询基础交易合同的演示占位，沿用当前申请的上下文，不接入外部系统。 */
    public void queryContractInfo(PreApplyContext context) {
        log.info("[L601 DEMO] 查询基础交易合同，本次仅演示调用顺序");
    }
}
