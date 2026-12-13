package com.scf.ploi.demo.infrastructure.query;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.scf.ploi.demo.application.query.LoiQueryService;
import com.scf.ploi.demo.application.query.vo.ActionVO;
import com.scf.ploi.demo.application.query.vo.LoiDetailVO;
import com.scf.ploi.demo.domain.loi.model.ApprovalFlowInfo;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.model.SigningElementRef;
import com.scf.ploi.demo.domain.loi.port.ApprovalSystemPort;
import com.scf.ploi.demo.domain.loi.port.LoiApplicationRepository;
import com.scf.ploi.demo.domain.loi.port.RiskSystemPort;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import com.scf.ploi.demo.infrastructure.mock.EbankNotifyStore;
import com.scf.ploi.demo.infrastructure.persistence.LoiApplicationMapper;
import com.scf.ploi.demo.infrastructure.persistence.LoiApplicationPO;
import com.scf.ploi.demo.infrastructure.persistence.OperationLogMapper;
import com.scf.ploi.demo.infrastructure.persistence.PreApplicationMapper;
import com.scf.ploi.general.application.SigningElementAppService;
import com.scf.ploi.general.application.SigningElementInfoVO;
import com.scf.ploi.general.infrastructure.mock.MarginPlatformCallStore;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoiQueryServiceImplTest {

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    @Test
    void detail_assemblesAllSections() {
        LoiApplicationMapper loiMapper = mock(LoiApplicationMapper.class);
        LoiApplicationPO po = new LoiApplicationPO();
        po.setApplyNo("LOI-Q1");
        po.setStatus("ACCEPTED");
        po.setCustomerName("客户A");
        po.setAmount(new BigDecimal("100000"));
        po.setCurrency("CNY");
        po.setStartDate(LocalDate.of(2026, 12, 1));
        po.setEndDate(LocalDate.of(2027, 12, 1));
        po.setGuaranteeType("履约保函");
        po.setChannel("EBANK");
        po.setSigningElementNo("SE001");
        po.setMarginAccountNo("MA001");
        po.setMasterContractNo(null);
        po.setCreditUse("流动资金");
        po.setCreditConfirmed(true);
        when(loiMapper.selectOne(any(QueryWrapper.class))).thenReturn(po);

        OperationLogMapper logMapper = mock(OperationLogMapper.class);
        when(logMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
        PreApplicationMapper preMapper = mock(PreApplicationMapper.class);
        when(preMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

        RiskSystemPort risk = mock(RiskSystemPort.class);
        when(risk.queryResult("LOI-Q1")).thenReturn(RiskCheckResult.pass());
        ApprovalSystemPort approval = mock(ApprovalSystemPort.class);
        when(approval.queryFlow("LOI-Q1", null)).thenReturn(new ApprovalFlowInfo("F1",
                Arrays.asList(new ApprovalFlowInfo.ApprovalNode("产品审核",
                        ApprovalFlowInfo.ApprovalNode.NodeStatus.PASSED, "同意", "mock岗"))));
        SigningElementAppService signing = mock(SigningElementAppService.class);
        when(signing.detail("SE001")).thenReturn(new SigningElementInfoVO("SE001", "ORG1", "SUB1",
                new BigDecimal("500000"), "CT001"));
        MarginPlatformCallStore marginStore = new MarginPlatformCallStore();
        marginStore.record("openAccount", "MA001", "LOI1");
        EbankNotifyStore ebankStore = mock(EbankNotifyStore.class);
        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);

        LoiQueryService svc = new LoiQueryServiceImpl(loiMapper, logMapper, preMapper, risk, approval,
                signing, marginStore, repo);

        LoiDetailVO detail = svc.detail("LOI-Q1");

        assertThat(detail.getBasic().getApplyNo()).isEqualTo("LOI-Q1");
        assertThat(detail.getBasic().getStatus()).isEqualTo("ACCEPTED");
        assertThat(detail.getCreditLimit().getCreditLimit()).isEqualByComparingTo("500000");
        assertThat(detail.getGuaranty().getOrgNo()).isEqualTo("ORG1");
        assertThat(detail.getRiskResult().isPassed()).isTrue();
        assertThat(detail.getCreditInfo().getCreditUse()).isEqualTo("流动资金");
        assertThat(detail.getApproval().getNodes()).hasSize(1);
        assertThat(detail.getFlows()).anyMatch(f -> f.getAction().equals("openAccount"));
    }

    @Test
    void actionsOf_acceptedStatus_returnsTwoActionsWithPaths() {
        LoiApplicationMapper loiMapper = mock(LoiApplicationMapper.class);
        OperationLogMapper logMapper = mock(OperationLogMapper.class);
        PreApplicationMapper preMapper = mock(PreApplicationMapper.class);
        RiskSystemPort risk = mock(RiskSystemPort.class);
        ApprovalSystemPort approval = mock(ApprovalSystemPort.class);
        SigningElementAppService signing = mock(SigningElementAppService.class);
        MarginPlatformCallStore marginStore = new MarginPlatformCallStore();
        EbankNotifyStore ebankStore = mock(EbankNotifyStore.class);

        LoiApplicationRepository repo = mock(LoiApplicationRepository.class);
        LoiApplicationDO a = LoiApplicationDO.submit(LoiApplyId.of("LOI-Q2"),
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", com.scf.ploi.demo.domain.loi.model.Channel.EBANK,
                new SigningElementRef("SE001"), new MarginAccountRef("MA001"), null);
        a.accept(OP, RiskCheckResult.pass());
        when(repo.findById(LoiApplyId.of("LOI-Q2"))).thenReturn(Optional.of(a));

        LoiQueryService svc = new LoiQueryServiceImpl(loiMapper, logMapper, preMapper, risk, approval,
                signing, marginStore, repo);

        List<ActionVO> actions = svc.actionsOf("LOI-Q2");

        assertThat(actions).extracting(ActionVO::getAction)
                .containsExactly("CONFIRM_CREDIT_INFO", "START_APPROVAL");
        assertThat(actions).extracting(ActionVO::getHttpPath)
                .containsExactly("PUT /loi-applications/LOI-Q2/credit-info",
                        "POST /loi-applications/LOI-Q2/approval");
        assertThat(actions).allMatch(v -> v.getRole().equals("CUSTOMER_MANAGER"));
    }
}
