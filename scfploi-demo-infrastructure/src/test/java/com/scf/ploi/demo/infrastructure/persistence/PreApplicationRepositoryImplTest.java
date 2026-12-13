package com.scf.ploi.demo.infrastructure.persistence;

import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.preapply.model.PreApplyId;
import com.scf.ploi.demo.domain.preapply.model.PreApplyStatus;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;
import com.scf.ploi.demo.domain.shared.Operator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:infratest2;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:schema.sql"
})
class PreApplicationRepositoryImplTest {

    @Autowired
    private PreApplicationRepositoryImpl repository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private PreApplicationDO newPending(String id, String channelCode, String channelBizNo) {
        return PreApplicationDO.apply(PreApplyId.of(id), channelCode, channelBizNo,
                new CustomerInfo("C001", "客户A"), Money.of("100000", "CNY"),
                DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                "履约保函",
                Arrays.asList(new Attachment("合同.pdf", "http://img/1.pdf"),
                        new Attachment("申请书.pdf", "http://img/2.pdf")),
                "SE001");
    }

    @Test
    void save_findByChannelBizNo_roundtrip() {
        PreApplicationDO p = newPending("PRE-T1", "CHANNEL_A", "BIZ-001");
        repository.save(p);

        PreApplicationDO loaded = repository.findByChannelBizNo("CHANNEL_A", "BIZ-001")
                .orElseThrow(AssertionError::new);
        assertThat(loaded.getStatus()).isEqualTo(PreApplyStatus.PENDING_CONFIRM);
        assertThat(loaded.getAmount().getAmount()).isEqualByComparingTo("100000");
        assertThat(loaded.getAttachments()).hasSize(2);
        assertThat(loaded.getAttachments().get(0).getFileName()).isEqualTo("合同.pdf");
        assertThat(repository.findById(PreApplyId.of("PRE-T1"))).isPresent();
        assertThat(repository.findByChannelBizNo("CHANNEL_A", "BIZ-999")).isEmpty();
    }

    @Test
    void save_updatesExisting() {
        PreApplicationDO p = newPending("PRE-T2", "CHANNEL_A", "BIZ-002");
        repository.save(p);
        p.reviewPassed(Operator.system());
        repository.save(p);

        PreApplicationDO loaded = repository.findByChannelBizNo("CHANNEL_A", "BIZ-002")
                .orElseThrow(AssertionError::new);
        assertThat(loaded.getStatus()).isEqualTo(PreApplyStatus.CONFIRMED);
    }

    /** 读取旧附件串和空申请时间，确认存量申请仍可恢复。 */
    @Test
    void findById_readsLegacyAttachments() {
        PreApplicationDO pending = newPending("PRE-T3", "CHANNEL_A", "BIZ-003");
        repository.save(pending);
        jdbcTemplate.update("UPDATE t_pre_application SET attachments = ? WHERE id = ?",
                "合同.pdf|http://img/1.pdf,申请书.pdf|http://img/2.pdf", pending.getId().getValue());

        PreApplicationDO loaded = repository.findById(pending.getId()).orElseThrow(AssertionError::new);
        assertThat(loaded.getApplicationTime()).isNull();
        assertThat(loaded.getAttachments()).containsExactlyElementsOf(pending.getAttachments());
    }
}
