package com.scf.ploi.demo.infrastructure.persistence;

import com.scf.ploi.demo.domain.loi.model.ApplyStatus;
import com.scf.ploi.demo.domain.loi.model.Channel;
import com.scf.ploi.demo.domain.loi.model.LoiApplicationDO;
import com.scf.ploi.demo.domain.loi.model.LoiApplyId;
import com.scf.ploi.demo.domain.loi.model.MarginAccountRef;
import com.scf.ploi.demo.domain.loi.model.RiskCheckResult;
import com.scf.ploi.demo.domain.loi.model.SigningElementRef;
import com.scf.ploi.demo.domain.loi.model.SupplementaryCreditInfo;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:infratest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:schema.sql"
})
class LoiApplicationRepositoryImplTest {

    /** 仓储集成测试使用真实的 MyBatis 接口和预申请持久化转换器。 */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @MapperScan("com.scf.ploi.demo.infrastructure.persistence")
    @Import({LoiApplicationRepositoryImpl.class, PreApplicationRepositoryImpl.class,
            PreApplicationConverter.class, OperationLogRepositoryImpl.class})
    static class InfraTestConfig {
    }

    @Autowired
    private LoiApplicationRepositoryImpl repository;

    private static final Operator OP = new Operator("RM001", "客户经理甲");

    private LoiApplicationDO newSubmitted(String applyNo) {
        return LoiApplicationDO.submit(LoiApplyId.of(applyNo),
                new CustomerInfo("C001", "客户A"), Money.of("100000.50", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函", Channel.EBANK,
                new SigningElementRef("SE001"), new MarginAccountRef("MA001"), "PRE1");
    }

    @Test
    void save_findById_roundtripAllFields() {
        LoiApplicationDO a = newSubmitted("LOI-T1");
        a.accept(OP, RiskCheckResult.pass());
        a.confirmCreditInfo(OP, new SupplementaryCreditInfo("流动资金", "应收账款回款", "无"));
        a.startApproval(OP);
        a.recordApprovalFlowId("F1");
        a.onApprovalPassed();
        a.sendToWorkflow(OP);
        a.onMasterContractGenerated("MC-1");
        a.popEvents();

        repository.save(a);

        LoiApplicationDO loaded = repository.findById(LoiApplyId.of("LOI-T1")).orElseThrow(AssertionError::new);
        assertThat(loaded.getStatus()).isEqualTo(ApplyStatus.MC_READY);
        assertThat(loaded.getCustomer().getCustomerNo()).isEqualTo("C001");
        assertThat(loaded.getCustomer().getCustomerName()).isEqualTo("客户A");
        assertThat(loaded.getAmount().getAmount()).isEqualByComparingTo(new BigDecimal("100000.50"));
        assertThat(loaded.getAmount().getCurrency()).isEqualTo("CNY");
        assertThat(loaded.getPeriod().getStart()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(loaded.getPeriod().getEnd()).isEqualTo(LocalDate.of(2027, 12, 1));
        assertThat(loaded.getGuaranteeType()).isEqualTo("履约保函");
        assertThat(loaded.getChannel()).isEqualTo(Channel.EBANK);
        assertThat(loaded.getSigningElement().getSigningElementNo()).isEqualTo("SE001");
        assertThat(loaded.getMarginAccount().getAccountNo()).isEqualTo("MA001");
        assertThat(loaded.getPreApplyNo()).isEqualTo("PRE1");
        assertThat(loaded.getMasterContractNo()).isEqualTo("MC-1");
        assertThat(loaded.getApprovalRound()).isEqualTo(1);
        assertThat(loaded.getApprovalFlowId()).isEqualTo("F1");
        assertThat(loaded.getJobRequestId()).startsWith("LOI-T1-");
        assertThat(loaded.isCreditInfoConfirmed()).isTrue();
        assertThat(loaded.getCreditInfo().getCreditUse()).isEqualTo("流动资金");
    }

    @Test
    void findByStatus_onlyReturnsMatchingStatus() {
        LoiApplicationDO a = newSubmitted("LOI-S1");
        a.accept(OP, RiskCheckResult.pass());
        repository.save(a);
        repository.save(newSubmitted("LOI-S2"));

        assertThat(repository.findByStatus(ApplyStatus.SUBMITTED)).hasSize(1);
        assertThat(repository.findByStatus(ApplyStatus.ACCEPTED))
                .extracting(l -> l.getId().getValue()).containsExactly("LOI-S1");
        assertThat(repository.findByStatus(ApplyStatus.MC_GENERATING)).isEmpty();
    }
}
