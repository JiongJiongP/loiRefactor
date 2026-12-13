package com.scf.bill.demo.adapter;

import com.scf.ploi.demo.api.common.ApiResponse;
import com.scf.ploi.demo.api.role.RequireRole;
import com.scf.ploi.demo.api.role.Role;
import com.scf.ploi.general.application.MarginAppService;
import lombok.Data;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 票据 stub——演示共性下沉（痛点 3）：
 * 票据产品复用 general 的 MarginAppService 同一份"开户+入金"实现，
 * 票据自己的编排留在本产品；渠道差异/个性化一律不进 general。
 */
@RestController
public class BillMarginController {

    private final MarginAppService marginAppService;

    public BillMarginController(MarginAppService marginAppService) {
        this.marginAppService = marginAppService;
    }

    @Data
    public static class OpenDepositRequest {
        private String accountNo;
        private String customerName;
        private String amount;
        private String currency;
    }

    @PostMapping("/bill/margin/open-deposit")
    @RequireRole(Role.CUSTOMER_MANAGER)
    public ApiResponse<Void> openDeposit(@RequestBody OpenDepositRequest req) {
        // 票据 stub 无客户端请求号：以账号作幂等键（演示共享入口传键；生产应传票据申请号）
        marginAppService.openAndDeposit(req.getAccountNo(), req.getCustomerName(),
                new BigDecimal(req.getAmount()), req.getCurrency(), req.getAccountNo());
        return ApiResponse.success(null);
    }
}
