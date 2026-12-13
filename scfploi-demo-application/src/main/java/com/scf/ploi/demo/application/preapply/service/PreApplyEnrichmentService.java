package com.scf.ploi.demo.application.preapply.service;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 保函开立申请标准要素处理服务，供全部渠道复用。 */
@Slf4j
@Service
public class PreApplyEnrichmentService {

    /** 补充保函开立申请标准要素的演示占位，沿用当前申请的上下文，不接入外部系统。 */
    public void enrichApplication(PreApplyContext context) {
        log.info("[L601 DEMO] 补充保函开立申请标准要素，本次仅演示调用顺序");
    }
}
