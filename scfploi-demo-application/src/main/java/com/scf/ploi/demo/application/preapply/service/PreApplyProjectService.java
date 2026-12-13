package com.scf.ploi.demo.application.preapply.service;

import com.scf.ploi.demo.application.preapply.context.PreApplyContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 项目处理服务，供A、B渠道复用。 */
@Slf4j
@Service
public class PreApplyProjectService {

    /** 查询项目的演示占位，沿用当前申请的上下文，不接入外部系统。 */
    public void queryProjectInfo(PreApplyContext context) {
        log.info("[L601 DEMO] 查询项目，本次仅演示调用顺序");
    }
}
