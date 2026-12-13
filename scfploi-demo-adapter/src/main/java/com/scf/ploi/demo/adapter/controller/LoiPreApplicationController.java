package com.scf.ploi.demo.adapter.controller;

import com.scf.ploi.demo.adapter.assembler.L601PreApplyAssembler;
import com.scf.ploi.demo.api.common.ApiResponse;
import com.scf.ploi.demo.api.dto.PreApplyReviewRequestDTO;
import com.scf.ploi.demo.api.role.RequireRole;
import com.scf.ploi.demo.api.role.Role;
import com.scf.ploi.demo.api.vo.L601PreApplyVO;
import com.scf.ploi.demo.application.preapply.command.PreApplyCommand;
import com.scf.ploi.demo.application.preapply.PreApplyResultDTO;
import com.scf.ploi.demo.application.preapply.StandardPreApplyPipeline;
import com.scf.ploi.demo.application.preapply.ReviewPreApplicationService;
import com.scf.ploi.demo.application.query.LoiQueryService;
import com.scf.ploi.demo.application.query.vo.PreApplyListVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 三方预申请入口：L601（渠道系统，无角色）+ 背景审核（客户经理）+ 列表。
 */
@RestController
public class LoiPreApplicationController {

    /** 预申请标准用例。 */
    private final StandardPreApplyPipeline pipeline;
    /** 公共报文到应用层命令的转换。 */
    private final L601PreApplyAssembler assembler;
    /** 背景审核用例。 */
    private final ReviewPreApplicationService reviewService;
    /** 预申请读模型查询。 */
    private final LoiQueryService queryService;

    /** 注入 L601 请求组装器以及预申请写入、审核和查询用例。 */
    public LoiPreApplicationController(StandardPreApplyPipeline pipeline,
                                       L601PreApplyAssembler assembler,
                                       ReviewPreApplicationService reviewService,
                                       LoiQueryService queryService) {
        this.pipeline = pipeline;
        this.assembler = assembler;
        this.reviewService = reviewService;
        this.queryService = queryService;
    }

    /** 接收所有渠道共用的 L601 报文，转换为命令后调用标准用例。 */
    @PostMapping("/loi/pre-apply")
    public ApiResponse<PreApplyResultDTO> preApply(@RequestBody L601PreApplyVO request) {
        PreApplyCommand command = assembler.toCommand(request);
        return ApiResponse.success(pipeline.execute(command));
    }

    /** 背景审核（客户经理）：通过→CONFIRMED（网银可见）；驳回→RETURNED（渠道可重推） */
    @PostMapping("/loi/pre-applications/{no}/review")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> review(@PathVariable("no") String preApplyNo,
                                    @RequestBody PreApplyReviewRequestDTO req) {
        reviewService.review(preApplyNo, req.getOperatorId(), req.getOperatorName(),
                req.getPass(), req.getReason());
        return ApiResponse.success(null);
    }

    /** 预申请列表（读模型直查） */
    @GetMapping("/loi-pre-applications")
    public ApiResponse<List<PreApplyListVO>> list() {
        return ApiResponse.success(queryService.preApplyList());
    }
}
