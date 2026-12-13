package com.scf.ploi.demo.adapter.controller;

import com.scf.ploi.demo.api.common.ApiResponse;
import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.api.dto.PreApplyReviewRequestDTO;
import com.scf.ploi.demo.api.role.RequireRole;
import com.scf.ploi.demo.api.role.Role;
import com.scf.ploi.demo.application.channel.PreApplyResultDTO;
import com.scf.ploi.demo.application.channel.StandardPreApplyPipeline;
import com.scf.ploi.demo.application.preapply.ReviewPreApplicationService;
import com.scf.ploi.demo.application.query.LoiQueryService;
import com.scf.ploi.demo.application.query.vo.PreApplyListVO;
import com.scf.ploi.demo.domain.shared.Operator;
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

    private final StandardPreApplyPipeline pipeline;
    private final ReviewPreApplicationService reviewService;
    private final LoiQueryService queryService;

    public LoiPreApplicationController(StandardPreApplyPipeline pipeline,
                                       ReviewPreApplicationService reviewService,
                                       LoiQueryService queryService) {
        this.pipeline = pipeline;
        this.reviewService = reviewService;
        this.queryService = queryService;
    }

    /** L601 三方渠道预申请（三板斧管道入口，无角色） */
    @PostMapping("/loi/pre-apply")
    public ApiResponse<PreApplyResultDTO> preApply(@RequestBody L601RequestDTO req) {
        return ApiResponse.success(pipeline.execute(req));
    }

    /** 背景审核（客户经理）：通过→CONFIRMED（网银可见）；驳回→RETURNED（渠道可重推） */
    @PostMapping("/loi/pre-applications/{no}/review")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> review(@PathVariable("no") String preApplyNo,
                                    @RequestBody PreApplyReviewRequestDTO req) {
        reviewService.review(preApplyNo, new Operator(req.getOperatorId(), req.getOperatorName()),
                req.getPass(), req.getReason());
        return ApiResponse.success(null);
    }

    /** 预申请列表（读模型直查） */
    @GetMapping("/loi-pre-applications")
    public ApiResponse<List<PreApplyListVO>> list() {
        return ApiResponse.success(queryService.preApplyList());
    }
}
