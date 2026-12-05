package com.scf.ploi.demo.application.query;

import com.scf.ploi.demo.application.query.vo.ActionVO;
import com.scf.ploi.demo.application.query.vo.LoiDetailVO;
import com.scf.ploi.demo.application.query.vo.LoiListVO;
import com.scf.ploi.demo.application.query.vo.PreApplyListVO;

import java.util.List;

/**
 * 读模型查询服务（接口在 application，实现在 infrastructure；查询不加载聚合）。
 */
public interface LoiQueryService {

    LoiDetailVO detail(String applyNo);

    List<LoiListVO> list();

    List<ActionVO> actionsOf(String applyNo);

    List<PreApplyListVO> preApplyList();
}
