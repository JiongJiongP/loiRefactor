-- 保函 DDD DEMO 表结构（H2, MODE=MySQL）
-- 与 boot 的 schema.sql 保持一致；general 两张表亦在此统一落地（见台账 Task 3 裁决）

CREATE TABLE IF NOT EXISTS t_pre_application (
    id               VARCHAR(40)  PRIMARY KEY,
    channel_code     VARCHAR(20)  NOT NULL,
    channel_biz_no   VARCHAR(64)  NOT NULL,
    -- 接入方申请时间，保留时区偏移；历史数据允许为空。
    application_time TIMESTAMP(9) WITH TIME ZONE,
    customer_no      VARCHAR(32),
    customer_name    VARCHAR(128),
    amount           DECIMAL(18, 2),
    currency         VARCHAR(8),
    start_date       DATE,
    end_date         DATE,
    guarantee_type   VARCHAR(64),
    attachments      VARCHAR(2000),
    signing_element_no VARCHAR(40),
    status           VARCHAR(32)  NOT NULL,
    used_by_apply_no VARCHAR(40),
    review_reason    VARCHAR(500),
    CONSTRAINT uk_channel_biz UNIQUE (channel_code, channel_biz_no)
);

CREATE TABLE IF NOT EXISTS t_loi_application (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    apply_no           VARCHAR(40)  NOT NULL,
    status             VARCHAR(32)  NOT NULL,
    customer_no        VARCHAR(32),
    customer_name      VARCHAR(128),
    amount             DECIMAL(18, 2),
    currency           VARCHAR(8),
    start_date         DATE,
    end_date           DATE,
    guarantee_type     VARCHAR(64),
    channel            VARCHAR(20),
    signing_element_no VARCHAR(40),
    margin_account_no  VARCHAR(40),
    pre_apply_no       VARCHAR(40),
    master_contract_no VARCHAR(64),
    approval_round     INT DEFAULT 0,
    approval_flow_id   VARCHAR(64),
    job_request_id     VARCHAR(64),
    job_submitted      TINYINT DEFAULT 0,
    remark             VARCHAR(500),
    credit_use         VARCHAR(128),
    repayment_source   VARCHAR(128),
    credit_remark      VARCHAR(500),
    credit_confirmed   TINYINT DEFAULT 0,
    create_time        TIMESTAMP,
    update_time        TIMESTAMP,
    CONSTRAINT uk_apply_no UNIQUE (apply_no)
);

CREATE TABLE IF NOT EXISTS t_operation_log (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id   VARCHAR(32),
    operator_name VARCHAR(64),
    action        VARCHAR(64),
    target_no     VARCHAR(64),
    remark        VARCHAR(500),
    create_time   TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_domain_event_outbox (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_type      VARCHAR(256) NOT NULL,
    payload         VARCHAR(4000),
    status          VARCHAR(16)  NOT NULL,
    retry_count     INT DEFAULT 0,
    next_retry_time TIMESTAMP,
    last_error      VARCHAR(1000),
    create_time     TIMESTAMP,
    update_time     TIMESTAMP
);

-- general 上下文（Task 3 裁决：统一在 boot schema 落地）

CREATE TABLE IF NOT EXISTS t_signing_element (
    signing_element_no  VARCHAR(40) PRIMARY KEY,
    customer_no         VARCHAR(32),
    customer_name       VARCHAR(128),
    org_no              VARCHAR(64),
    subject_no          VARCHAR(64),
    credit_limit        DECIMAL(18, 2),
    contract_instance_no VARCHAR(64),
    status              VARCHAR(16)
);

CREATE TABLE IF NOT EXISTS t_margin_account (
    account_no     VARCHAR(40) PRIMARY KEY,
    customer_name  VARCHAR(128),
    status         VARCHAR(16) NOT NULL,
    deposit_amount DECIMAL(18, 2),
    currency       VARCHAR(8)
);
