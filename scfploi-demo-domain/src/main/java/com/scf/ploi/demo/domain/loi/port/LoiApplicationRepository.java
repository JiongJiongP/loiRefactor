package com.scf.ploi.demo.domain.loi.port;

import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;

import java.util.List;
import java.util.Optional;

/**
 * 开立申请仓储端口（命令路径专用，查询路径走读模型直查 mapper，不加载聚合）。
 * <p>
 * save 契约：全量覆盖式保存（聚合"置空"语义必须落库——退回清 flowId、回滚清 flowId/remark）。
 * 实现不得用默认跳过 null 字段的 updateById，见 infrastructure 实现类注释与实施指南 §5。
 */
public interface LoiApplicationRepository {

    Optional<LoiApplicationDO> findById(LoiApplyId id);

    void save(LoiApplicationDO application);

    /** 定时任务按状态捞取聚合（主合同状态检查：MC_GENERATING）。 */
    List<LoiApplicationDO> findByStatus(ApplyStatus status);
}
