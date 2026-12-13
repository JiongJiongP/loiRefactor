package com.scf.bill.demo.adapter;

import com.scf.ploi.general.application.MarginAppService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 票据 stub：演示票据产品复用 general 同一份保证金"开户+入金"逻辑（痛点 3 的解法）。
 * 票据自己的编排留在本产品，共性实现只在 general 一份。
 */
class BillMarginControllerTest {

    private MarginAppService marginAppService = mock(MarginAppService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new BillMarginController(marginAppService)).build();
    }

    @Test
    void openDeposit_callsSharedMarginAppService() throws Exception {
        mockMvc.perform(post("/bill/margin/open-deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNo\":\"MA-BILL-1\",\"customerName\":\"票据客户\","
                                + "\"amount\":\"200000\",\"currency\":\"CNY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"));

        verify(marginAppService).openAndDeposit(eq("MA-BILL-1"), eq("票据客户"),
                eq(new BigDecimal("200000")), eq("CNY"), eq("MA-BILL-1"));
    }
}
