package com.scf.ploi.general.adapter;

import com.scf.ploi.demo.api.common.ApiResponse;
import com.scf.ploi.demo.api.dto.CreateSigningElementRequestDTO;
import com.scf.ploi.demo.api.role.RequireRole;
import com.scf.ploi.demo.api.role.Role;
import com.scf.ploi.general.application.SigningElementAppService;
import com.scf.ploi.general.application.SigningPartiesVO;
import com.scf.ploi.general.domain.model.SigningElementDO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 签约要素入口（general 自包含小上下文）。
 * parties 接口演示合同中心的入站防腐（无角色，系统间调用）。
 */
@RestController
public class SigningElementController {

    private final SigningElementAppService appService;

    public SigningElementController(SigningElementAppService appService) {
        this.appService = appService;
    }

    /** 新增签约要素（客户经理页面；所有权归 general，保函/票据共用）。 */
    @PostMapping("/signing-elements")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> create(@RequestBody CreateSigningElementRequestDTO req) {
        SigningElementDO e = SigningElementDO.create(req.getSigningElementNo(), req.getCustomerNo(),
                req.getCustomerName(), req.getOrgNo(), req.getSubjectNo(), req.getCreditLimit(),
                req.getContractInstanceNo());
        appService.create(e);
        return ApiResponse.success(null);
    }

    /** 合同中心入站查询：签约主体/机构（无角色，系统间调用，演示入站防腐）。 */
    @GetMapping("/signing-elements/{no}/parties")
    public ApiResponse<SigningPartiesVO> parties(@PathVariable("no") String no) {
        return ApiResponse.success(appService.parties(no));
    }
}
