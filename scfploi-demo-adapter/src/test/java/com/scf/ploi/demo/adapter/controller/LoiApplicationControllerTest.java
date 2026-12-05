package com.scf.ploi.demo.adapter.controller;

import com.scf.ploi.demo.adapter.aop.RequireRoleAspect;
import com.scf.ploi.demo.application.loi.AcceptLoiApplicationService;
import com.scf.ploi.demo.application.loi.BookAndIssueService;
import com.scf.ploi.demo.application.loi.ConfirmCreditInfoService;
import com.scf.ploi.demo.application.loi.HandleApprovalCallbackService;
import com.scf.ploi.demo.application.loi.ResendToWorkflowService;
import com.scf.ploi.demo.application.loi.RollbackToAcceptService;
import com.scf.ploi.demo.application.loi.SendToWorkflowService;
import com.scf.ploi.demo.application.loi.StartApprovalService;
import com.scf.ploi.demo.application.loi.SubmitLoiApplicationService;
import com.scf.ploi.demo.application.query.LoiQueryService;
import com.scf.ploi.demo.application.query.vo.ActionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.filter.RequestContextFilter;

import java.util.Arrays;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用 standalone MockMvc + AspectJProxyFactory 织入角色切面（adapter 模块无主应用类，
 * @WebMvcTest 切片在该模块注册控制器不可靠——见台账 Task 13 裁决）。
 */
class LoiApplicationControllerTest {

    private SubmitLoiApplicationService submitService = mock(SubmitLoiApplicationService.class);
    private AcceptLoiApplicationService acceptService = mock(AcceptLoiApplicationService.class);
    private ConfirmCreditInfoService confirmService = mock(ConfirmCreditInfoService.class);
    private StartApprovalService startApprovalService = mock(StartApprovalService.class);
    private HandleApprovalCallbackService callbackService = mock(HandleApprovalCallbackService.class);
    private SendToWorkflowService sendService = mock(SendToWorkflowService.class);
    private ResendToWorkflowService resendService = mock(ResendToWorkflowService.class);
    private RollbackToAcceptService rollbackService = mock(RollbackToAcceptService.class);
    private BookAndIssueService bookService = mock(BookAndIssueService.class);
    private LoiQueryService queryService = mock(LoiQueryService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LoiApplicationController controller = new LoiApplicationController(submitService, acceptService,
                confirmService, startApprovalService, callbackService, sendService, resendService,
                rollbackService, bookService, queryService);
        AspectJProxyFactory factory = new AspectJProxyFactory(controller);
        factory.addAspect(new RequireRoleAspect());
        LoiApplicationController proxied = factory.getProxy();
        mockMvc = MockMvcBuilders.standaloneSetup(proxied)
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestContextFilter()) // 填充 RequestContextHolder，切面依赖
                .build();
    }

    @Test
    void accept_withCustomerManagerRole_ok() throws Exception {
        mockMvc.perform(post("/loi-applications/LOI1/accept")
                        .header("X-ROLE", "CUSTOMER_MANAGER")
                        .header("X-OPERATOR-ID", "RM001")
                        .header("X-OPERATOR-NAME", "客户经理甲"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"));
        verify(acceptService).accept(eq("LOI1"), any());
    }

    @Test
    void accept_withoutRole_forbidden() throws Exception {
        mockMvc.perform(post("/loi-applications/LOI1/accept")
                        .header("X-OPERATOR-ID", "RM001")
                        .header("X-OPERATOR-NAME", "客户经理甲"))
                .andExpect(status().isForbidden());
    }

    @Test
    void accept_wrongRole_forbidden() throws Exception {
        mockMvc.perform(post("/loi-applications/LOI1/accept")
                        .header("X-ROLE", "WRONG_ROLE"))
                .andExpect(status().isForbidden());
    }

    @Test
    void actions_returnsAllowedActions() throws Exception {
        when(queryService.actionsOf("LOI1")).thenReturn(Arrays.asList(
                new ActionVO("CONFIRM_CREDIT_INFO", "PUT /loi-applications/LOI1/credit-info", "CUSTOMER_MANAGER"),
                new ActionVO("START_APPROVAL", "POST /loi-applications/LOI1/approval", "CUSTOMER_MANAGER")));

        mockMvc.perform(get("/loi-applications/LOI1/actions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].action").value("CONFIRM_CREDIT_INFO"))
                .andExpect(jsonPath("$.data[1].httpPath").value("POST /loi-applications/LOI1/approval"));
    }

    @Test
    void approvalCallback_noRoleNeeded() throws Exception {
        mockMvc.perform(post("/loi-applications/LOI1/approval-result")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"result\":\"PASSED\",\"flowId\":\"F1\",\"remark\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"));
        verify(callbackService).handle(eq("LOI1"), any());
    }
}
