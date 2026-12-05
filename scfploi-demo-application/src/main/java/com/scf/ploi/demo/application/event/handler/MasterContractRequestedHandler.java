package com.scf.ploi.demo.application.event.handler;

import com.scf.ploi.demo.application.event.DomainEventHandler;
import com.scf.ploi.demo.domain.loi.event.MasterContractRequestedEvent;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.port.JobSystemPort;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * MasterContractRequested 处理器：调作业系统生成主合同。
 * 幂等：下游幂等键 = jobRequestId——当前请求号已提交则跳过；重发作业生成新请求号，再次调用。
 */
@Component
public class MasterContractRequestedHandler implements DomainEventHandler<MasterContractRequestedEvent> {

    private static final Logger log = LoggerFactory.getLogger(MasterContractRequestedHandler.class);

    private final LoiApplicationRepository repository;
    private final JobSystemPort jobSystem;

    public MasterContractRequestedHandler(LoiApplicationRepository repository, JobSystemPort jobSystem) {
        this.repository = repository;
        this.jobSystem = jobSystem;
    }

    @Override
    @Transactional
    public void handle(MasterContractRequestedEvent event) {
        Optional<LoiApplicationDO> found = repository.findById(LoiApplyId.of(event.getApplyNo()));
        if (!found.isPresent()) {
            log.warn("发送作业事件对应的申请不存在，跳过：{}", event.getApplyNo());
            return;
        }
        LoiApplicationDO loi = found.get();
        if (!event.getJobRequestId().equals(loi.getJobRequestId())) {
            log.info("过期请求号的发送作业事件，跳过：{} eventRequest={} currentRequest={}",
                    event.getApplyNo(), event.getJobRequestId(), loi.getJobRequestId());
            return;
        }
        if (loi.isJobSubmitted()) {
            log.info("本轮作业已提交，幂等跳过：{} request={}", event.getApplyNo(), event.getJobRequestId());
            return;
        }
        jobSystem.submit(event.getApplyNo(), event.getJobRequestId());
        loi.markJobSubmitted();
        repository.save(loi);
    }
}
