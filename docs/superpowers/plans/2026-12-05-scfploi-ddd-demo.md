# 保函 DDD 重构 DEMO 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在 D:\work\code\sqlinject 下建成可运行的保函 DDD 重构主干 DEMO（8 个 Maven 模块 + README + 实施指南），七环节全流程可演示。

**Architecture:** 充血聚合（PreApplicationDO / LoiApplicationDO）+ 手写状态机（guard + 迁移表）承载全部业务规则；应用服务做用例编排（load → 外呼 → aggregate.action → save → publishAll → audit）；L601 走三板斧管道（前置层渠道适配器 → 标准层 → 编排层扩展点）；领域事件走 outbox 可靠投递；外部系统全部 mock 防腐。

**Tech Stack:** Java 8（maven.compiler.release=8）、Spring Boot 2.7.18、MyBatis-Plus 3.5.7、Lombok 1.18.30、H2 2.1.214（内存库）、JUnit 5 + AssertJ + Mockito、Maven 3.9。

**Spec:** `docs/2026-12-05-scfploi-ddd-demo-design.md`（计划与 spec 冲突时以 spec 为准；spec 的 §15 假设、附录 A 迁移表是本计划的规则来源）

## Global Constraints

- 命名（spec §5.4）：聚合 `XxxDO`、持久化 `XxxPO`、报文/请求响应 `XxxDTO`、读模型 `XxxVO`、应用服务 `XxxService`、Controller `XxxController`、领域事件 `XxxEvent`、领域值对象语义命名（Money/DateRange/…，**不叫 XxxVO**）
- 依赖方向（spec §5.2）：domain 零依赖；application → domain/api/general；infrastructure → domain/application/general；adapter → application/api；general → api；boot → 全部
- 领域事件仅 3 个：`LoiApprovalStartedEvent` / `MasterContractRequestedEvent` / `LoiIssuedEvent`，其余状态迁移不发事件（spec §6.4）
- 聚合动作方法：guard 失败抛 `BusinessException(code, message)` 且**状态不变**；动作方法内不调外部系统
- 用例模板（spec §7.2）：load → 外呼外部系统 → `aggregate.action(...)` → save → `publishAll(popEvents())` → 审计落表，同一事务
- 状态机迁移表以 spec 附录 A 为准；`CONFIRMED` 预申请重推直接报错（业务确认）
- 包名：ploi `com.scf.ploi.demo.*`，general `com.scf.ploi.general.*`，bill `com.scf.bill.demo.*`
- 提交信息末尾固定追加 `Co-Authored-By: Claude Code <noreply@anthropic.com>`

## Review Focus

1. 已确认（CONFIRMED）或已使用（USED）的预申请被渠道重推 → 必须报错且不改状态、不落新数据（spec 附录 A.1）→ Task 9 管道测试覆盖
2. 审批退回发起人后重新发起审批 → `approvalRound` +1、旧 `approvalFlowId` 保留在历史字段、新事件携带新轮次，不能误判为重试（spec §10 幂等设计）→ Task 5 聚合测试 + Task 11 handler 测试覆盖
3. outbox 同一条事件重投 → handler 不重复创建第二个审批流/作业请求（幂等：检查聚合本轮是否已有 flowId/jobRequestId）→ Task 8 + Task 11 覆盖
4. 受理时风控不通过或账户中台开户入金失败 → 直接报错、状态仍为 SUBMITTED、可再次受理（业务确认）→ Task 10 覆盖
5. 定时检查只处理 MC_GENERATING；主合同生成失败进入 MC_FAILED 后不会被定时任务再次触发（只能重发或回滚）→ Task 11 覆盖

---

### Task 1: 工程骨架（git + 父 POM + 8 模块 + boot 可启动）

**Files:**
- Create: `.gitignore`（target/、.idea/、*.iml）
- Create: `pom.xml`（父 POM：packaging=pom，properties：`maven.compiler.release=8`、`spring-boot.version=2.7.18`、`mybatis-plus.version=3.5.7`、`lombok.version=1.18.30`、`h2.version=2.1.214`；dependencyManagement 管理上述版本；modules 8 个：scfploi-demo-boot / scfploi-demo-adapter / scfploi-demo-api / scfploi-demo-application / scfploi-demo-domain / scfploi-demo-infrastructure / scfploi-demo-general / scfpbill-demo）
- Create: 各模块 `pom.xml`，依赖按 Global Constraints 的依赖方向：
  - api：lombok；domain：lombok + junit-jupiter(test) + assertj(test)
  - application：domain、api、general、spring-context、spring-tx、lombok + 测试依赖
  - infrastructure：domain、application、general、mybatis-plus-boot-starter、spring-boot-starter、h2(runtime)、lombok + spring-boot-starter-test
  - adapter：application、api、spring-boot-starter-web、spring-boot-starter-aop、lombok + spring-boot-starter-test
  - general：api、spring-context、spring-boot-starter-web、mybatis-plus-boot-starter、lombok + spring-boot-starter-test（general 自包含，结构见 Task 3）
  - boot：全部模块 + spring-boot-starter-web + h2(runtime) + mybatis-plus-boot-starter + spring-boot-starter-test
  - scfpbill-demo：general、api、spring-boot-starter-web、lombok + spring-boot-starter-test
- Create: `scfploi-demo-boot/src/main/java/com/scf/ploi/demo/boot/ScfploiDemoApplication.java`（@SpringBootApplication(scanBasePackages="com.scf") + main）
- Create: `scfploi-demo-boot/src/main/resources/application.yml`（datasource url `jdbc:h2:mem:ploi;MODE=MySQL;DB_CLOSE_DELAY=-1`，driver org.h2.Driver，user sa；`spring.sql.init.mode=always`；`spring.task.scheduling` 默认；mybatis-plus `map-underscore-to-camel-case: true`、`mapper-locations: classpath*:mapper/*.xml`（预留））

**Interfaces:**
- Produces: 8 个模块坐标；boot 应用类；application.yml 中 mock 配置前缀 `demo.*`（Task 7 使用）

- [ ] **Step 1: git init 并创建骨架**
Run: `cd /d/work/code/sqlinject && git init -b main`
- [ ] **Step 2: 写父 POM 与 8 个模块 POM、.gitignore、启动类、application.yml**
- [ ] **Step 3: 验证编译**
Run: `cd /d/work/code/sqlinject && mvn -q -DskipTests compile`
Expected: BUILD SUCCESS
- [ ] **Step 4: 验证 boot 能启动**
Run: `mvn -q -pl scfploi-demo-boot -am spring-boot:run`（观察 Started 后 Ctrl+C）
Expected: `Started ScfploiDemoApplication`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "chore: maven 多模块骨架（Java 8 / Boot 2.7.18 / MyBatis-Plus / H2）"`（追加署名行）

### Task 2: api 契约模块

**Files:**
- Create: `scfploi-demo-api/src/main/java/com/scf/ploi/demo/api/role/Role.java`（enum：CUSTOMER_MANAGER）
- Create: `.../api/role/RequireRole.java`（@Target(METHOD) @Retention(RUNTIME)，value: Role[]）
- Create: `.../api/common/ApiResponse.java`（code/message/data，success()/error(code,msg) 静态工厂）
- Create: `.../api/common/ErrorCode.java`（HTTP 层码：BAD_REQUEST、UNAUTHORIZED、FORBIDDEN、NOT_FOUND、BUSINESS_ERROR）
- Create: `.../api/dto/L601RequestDTO.java`（channelCode、channelBizNo、Map<String,Object> body）
- Create: `.../api/dto/PreApplyReviewRequestDTO.java`（operatorId、operatorName、pass:boolean、reason）
- Create: `.../api/dto/SubmitLoiApplicationRequestDTO.java`（customerNo、customerName、amount、currency、startDate、endDate、guaranteeType、channel、signingElementNo、marginAccountNo、preApplyNo(可空)）
- Create: `.../api/dto/ConfirmCreditInfoRequestDTO.java`（creditUse、repaymentSource、remark、operatorId、operatorName）
- Create: `.../api/dto/ApprovalCallbackRequestDTO.java`（result: PASSED/RETURN_INITIATOR/RETURN_CUSTOMER、flowId、remark）
- Create: `.../api/dto/RollbackRequestDTO.java`（operatorId、operatorName、remark）
- Create: `.../api/dto/OperatorHeader.java`（常量：X-OPERATOR-ID、X-OPERATOR-NAME、X-ROLE）

**Interfaces:**
- Produces: 上述类型的完整包名；`RequireRole` 供 Task 13 AOP 使用；所有 DTO 供 adapter/application 使用

- [ ] **Step 1: 写全部 DTO/enum/annotation**
- [ ] **Step 2: 验证编译**
Run: `mvn -q -pl scfploi-demo-api -am -DskipTests compile`
Expected: BUILD SUCCESS
- [ ] **Step 3: Commit**
`git add -A && git commit -m "feat(api): 契约模块——角色/注解/通用响应/入站 DTO"`

### Task 3: general 模块（签约要素 + 保证金 + 账户中台 mock）

**Files:**
- Create: `scfploi-demo-general/src/main/java/com/scf/ploi/general/domain/model/SigningElementDO.java`
  - 字段：signingElementNo、customerNo、customerName、orgNo(签约机构)、subjectNo(签约主体)、creditLimit(BigDecimal)、contractInstanceNo、status(ACTIVE)
  - 方法：`static SigningElementDO create(String no, String customerNo, String customerName, String orgNo, String subjectNo, BigDecimal creditLimit, String contractInstanceNo)`
- Create: `.../general/domain/model/MarginAccountDO.java`
  - 字段：accountNo、customerName、status(enum MarginAccountStatus: PREOPENED/OPENED/DEPOSITED)、depositAmount(BigDecimal)、currency(String)
  - 方法：`static MarginAccountDO open(String accountNo, String customerName)`（PREOPENED）、`void opened()`、`void deposited(BigDecimal amount, String currency)`（guard：必须按 PREOPENED→OPENED→DEPOSITED 顺序）
- Create: `.../general/domain/port/SigningElementRepository.java`、`.../general/domain/port/MarginAccountRepository.java`（findById + save）
- Create: `.../general/domain/port/MarginMiddlePlatformPort.java`：`void openAccount(String accountNo, String customerName)`、`void deposit(String accountNo, BigDecimal amount, String currency)`
- Create: `.../general/domain/service/MarginAccountDomainService.java`：`void openAndDeposit(MarginAccountDO account, BigDecimal amount, String currency)`（调 port 两次，落 OPENED/DEPOSITED）
- Create: `.../general/application/SigningElementAppService.java`：`void create(SigningElementDO e)`（已存在同号报错）、`boolean exists(String no)`、`SigningPartiesVO parties(String no)`（orgNo/subjectNo/contractInstanceNo，找不到报错）
- Create: `.../general/application/MarginAppService.java`：`void openAndDeposit(String accountNo, String customerName, BigDecimal amount, String currency)`（load or open → domainService → save；**这是跨产品共用的应用服务入口**）
- Create: `.../general/infrastructure/persistence/`：`SigningElementPO/Mapper/RepositoryImpl`、`MarginAccountPO/Mapper/RepositoryImpl`（PO 与 DO 同字段平铺）
- Create: `.../general/infrastructure/mock/MockMarginMiddlePlatform.java`（@Component 实现 port；可配置 `demo.margin.fail: false`，true 时 deposit 抛 BusinessException("MARGIN_DEPOSIT_FAILED")；记录调用日志到内存 store `MarginPlatformCallStore`）
- Create: `.../general/adapter/SigningElementController.java`：`POST /signing-elements`（@RequireRole(CUSTOMER_MANAGER)）、`GET /signing-elements/{no}/parties`（合同中心入站演示，无角色）
- Create: `.../general/domain/BusinessException.java` + `ErrorCode`（general 内独立，不依赖 ploi domain；含 DUPLICATE_SIGNING_ELEMENT、SIGNING_ELEMENT_NOT_FOUND、MARGIN_STATE_ILLEGAL、MARGIN_DEPOSIT_FAILED）
- Test: `.../general/domain/model/MarginAccountDOTest.java`

**Interfaces:**
- Consumes: api（Role/RequireRole/ApiResponse）
- Produces: `SigningElementAppService.exists/parties/create`、`MarginAppService.openAndDeposit`、`SigningPartiesVO`——ploi 的 Task 10/12 依赖这些签名

- [ ] **Step 1: 写失败测试 `MarginAccountDOTest`**

```java
void openAndDeposit_mustFollowOrder() {
    MarginAccountDO a = MarginAccountDO.open("MA001", "客户A");
    assertThatThrownBy(() -> a.deposited(new BigDecimal("100000"), "CNY"))
        .isInstanceOf(BusinessException.class).extracting("code").isEqualTo("MARGIN_STATE_ILLEGAL");
    a.opened();
    a.deposited(new BigDecimal("100000"), "CNY");
    assertThat(a.getStatus()).isEqualTo(MarginAccountStatus.DEPOSITED);
}
```

- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-general test -Dtest=MarginAccountDOTest`
Expected: FAIL（类不存在）
- [ ] **Step 3: 实现 general 全部类**（DO/port/service/PO/Mapper/mock/Controller/app services）
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-general -am test`
Expected: PASS
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(general): 签约要素+保证金共享上下文（含账户中台 mock）"`

### Task 4: ploi domain——共享值对象 + PreApplicationDO 聚合

**Files:**
- Create: `scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/shared/BusinessException.java`（code + message；code 用 enum `ErrorCode`：ILLEGAL_STATE、DUPLICATE_PUSH、RISK_FAILED、MARGIN_FAILED、CUSTOMER_MISMATCH、SIGNING_ELEMENT_MISSING、DATA_NOT_FOUND）
- Create: `.../domain/shared/Money.java`（amount BigDecimal>0、currency String 非空；`Money of(String amount, String currency)`）
- Create: `.../domain/shared/DateRange.java`（start/end LocalDate，start<=end）
- Create: `.../domain/shared/CustomerInfo.java`（customerNo、customerName）
- Create: `.../domain/shared/Operator.java`（operatorId、operatorName；`static Operator system()`）
- Create: `.../domain/shared/DomainEvent.java`（marker interface）
- Create: `.../domain/preapply/model/PreApplyId.java`（`static PreApplyId next()`：PRE+yyyyMMddHHmmss+3位随机；`static PreApplyId of(String value)`；`String getValue()`）
- Create: `.../domain/preapply/model/PreApplyStatus.java`（PENDING_CONFIRM、CONFIRMED、RETURNED、USED）
- Create: `.../domain/preapply/model/Attachment.java`（fileName、fileUrl）
- Create: `.../domain/preapply/model/PreApplicationDO.java`
  - 字段：id、channelCode、channelBizNo、customer、amount、period、guaranteeType、attachments、signingElementNo、status、usedByApplyNo、reviewReason
  - `static PreApplicationDO apply(PreApplyId id, String channelCode, String channelBizNo, CustomerInfo customer, Money amount, DateRange period, String guaranteeType, List<Attachment> attachments, String signingElementNo)`（初始 PENDING_CONFIRM）
  - `void reviewPassed(Operator op)`（guard PENDING_CONFIRM → CONFIRMED）
  - `void reviewRejected(Operator op, String reason)`（guard PENDING_CONFIRM → RETURNED）
  - `void repush(CustomerInfo customer, Money amount, DateRange period, String guaranteeType, List<Attachment> attachments, String signingElementNo)`（guard RETURNED → PENDING_CONFIRM；其余状态抛 ILLEGAL_STATE，CONFIRMED 报错信息"已确认不允许重推"）
  - `void markUsed(String applyNo)`（guard CONFIRMED → USED，记录 usedByApplyNo）
- Create: `.../domain/preapply/port/PreApplicationRepository.java`：`Optional<PreApplicationDO> findById(PreApplyId)`、`Optional<PreApplicationDO> findByChannelBizNo(String channelCode, String channelBizNo)`、`void save(PreApplicationDO)`
- Test: `.../domain/preapply/model/PreApplicationDOTest.java`

**Interfaces:**
- Produces: 上述签名；Task 9/10 消费

- [ ] **Step 1: 写失败测试 `PreApplicationDOTest`**（四个用例：初始状态 PENDING_CONFIRM；reviewPassed/reviewRejected 仅 PENDING_CONFIRM 可用；repush 仅 RETURNED 可用且 CONFIRMED 报错；markUsed 仅 CONFIRMED）
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-domain test -Dtest=PreApplicationDOTest`
- [ ] **Step 3: 实现上述全部类**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-domain test`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(domain): 值对象+PreApplicationDO 聚合与状态机"`

### Task 5: ploi domain——LoiApplicationDO 状态机 + 3 事件 + ports

**Files:**
- Create: `.../domain/loi/model/LoiApplyId.java`（`static LoiApplyId next()`：LOI+yyyyMMddHHmmss+3位随机；`static LoiApplyId of(String value)`；`String getValue()`。应用服务对外用 String applyNo，内部经 of() 转换）
- Create: `.../domain/loi/model/ApplyStatus.java`（SUBMITTED、ACCEPTED、IN_APPROVAL、APPROVED、MC_GENERATING、MC_READY、ISSUED、MC_FAILED、RETURNED_TO_CUSTOMER）
- Create: `.../domain/loi/model/ApplyAction.java`（ACCEPT、CONFIRM_CREDIT_INFO、START_APPROVAL、SEND_TO_WORKFLOW、RESEND_TO_WORKFLOW、ROLLBACK、BOOK_AND_ISSUE）
- Create: `.../domain/loi/model/Channel.java`（EBANK、CHANNEL_A、CHANNEL_B、CHANNEL_C、DIRECT）
- Create: `.../domain/loi/model/SigningElementRef.java`（signingElementNo）、`MarginAccountRef.java`（accountNo）
- Create: `.../domain/loi/model/SupplementaryCreditInfo.java`（creditUse、repaymentSource、remark）
- Create: `.../domain/loi/model/RiskCheckResult.java`（passed、List<String> reasons；`static RiskCheckResult pass()`/`fail(String...)`）
- Create: `.../domain/loi/model/JobStatus.java`（PROCESSING、SUCCESS、FAILED）、`JobQueryResult.java`（status、contractNo(成功时有)、reason(失败时有)）
- Create: `.../domain/loi/model/ApprovalFlowInfo.java`（flowId、List<ApprovalNode>；ApprovalNode：postName、status(PENDING/PASSED)、opinion、operatedBy）
- Create: `.../domain/loi/event/LoiApprovalStartedEvent.java`（applyNo、approvalRound）
- Create: `.../domain/loi/event/MasterContractRequestedEvent.java`（applyNo、jobRequestId）
- Create: `.../domain/loi/event/LoiIssuedEvent.java`（applyNo、masterContractNo）
- Create: `.../domain/loi/model/LoiApplicationDO.java`（按 spec §6.2 字段 + approvalRound/approvalFlowId/jobRequestId + creditInfoConfirmed boolean + List<DomainEvent> events）：
  - `static LoiApplicationDO submit(LoiApplyId id, CustomerInfo customer, Money amount, DateRange period, String guaranteeType, Channel channel, SigningElementRef signingElement, MarginAccountRef marginAccount, String preApplyNo)`（SUBMITTED）
  - `void accept(Operator op, RiskCheckResult risk)`（guard SUBMITTED + risk.passed → ACCEPTED）
  - `void confirmCreditInfo(Operator op, SupplementaryCreditInfo info)`（guard ACCEPTED；自环；置 creditInfoConfirmed=true）
  - `void startApproval(Operator op)`（guard ACCEPTED + creditInfoConfirmed；approvalRound+1；→ IN_APPROVAL；events.add(new LoiApprovalStartedEvent(applyNo, approvalRound))）
  - `void recordApprovalFlowId(String flowId)`（guard IN_APPROVAL 且 approvalFlowId==null；回填）
  - `void onApprovalPassed()`（guard IN_APPROVAL → APPROVED）
  - `void onApprovalReturnedToInitiator(String remark)`（guard IN_APPROVAL → ACCEPTED，remark 记录）
  - `void onApprovalReturnedToCustomer(String remark)`（guard IN_APPROVAL → RETURNED_TO_CUSTOMER 终态）
  - `void sendToWorkflow(Operator op)`（guard APPROVED；jobRequestId=`applyNo+"-"+UUID前8位`；→ MC_GENERATING；events.add(new MasterContractRequestedEvent(applyNo, jobRequestId))）
  - `void resendToWorkflow(Operator op)`（guard MC_FAILED；重新生成 jobRequestId；→ MC_GENERATING；发事件）
  - `void onMasterContractGenerated(String contractNo)`（guard MC_GENERATING → MC_READY；masterContractNo 回填）
  - `void onMasterContractFailed(String reason)`（guard MC_GENERATING → MC_FAILED）
  - `void bookAndIssue(Operator op)`（guard MC_READY → ISSUED；events.add(new LoiIssuedEvent(applyNo, masterContractNo))）
  - `void rollbackToAccept(Operator op, String remark)`（guard APPROVED|MC_FAILED|MC_READY → ACCEPTED）
  - `List<DomainEvent> popEvents()`（取出并清空）
  - `static List<ApplyAction> allowedActions(ApplyStatus status)`（迁移表：SUBMITTED→[ACCEPT]；ACCEPTED→[CONFIRM_CREDIT_INFO, START_APPROVAL]；IN_APPROVAL→[]；APPROVED→[SEND_TO_WORKFLOW, ROLLBACK]；MC_GENERATING→[]；MC_READY→[BOOK_AND_ISSUE, ROLLBACK]；MC_FAILED→[RESEND_TO_WORKFLOW, ROLLBACK]；ISSUED/RETURNED_TO_CUSTOMER→[]）
- Create: `.../domain/loi/port/LoiApplicationRepository.java`（findById、save、findByStatus(ApplyStatus)）
- Create: `.../domain/loi/port/RiskSystemPort.java`（`RiskCheckResult check(String applyNo, CustomerInfo customer)`、`RiskCheckResult queryResult(String applyNo)`）
- Create: `.../domain/loi/port/ApprovalSystemPort.java`（`String startFlow(String applyNo, int round)`、`ApprovalFlowInfo queryFlow(String applyNo, String flowId)`）
- Create: `.../domain/loi/port/JobSystemPort.java`（`void submit(String applyNo, String jobRequestId)`、`JobQueryResult queryStatus(String applyNo, String jobRequestId)`）
- Create: `.../domain/loi/port/CoreSystemPort.java`（`void bookAndIssue(String applyNo, Money amount, String masterContractNo, CustomerInfo customer)`）
- Create: `.../domain/loi/port/EbankNotifierPort.java`（`void notifyIssued(String applyNo)`）
- Test: `.../domain/loi/model/LoiApplicationDOTest.java`

**Interfaces:**
- Consumes: Task 4 的共享值对象
- Produces: 上述全部签名——Task 6~14 依赖；`allowedActions` 是 actions 查询的唯一事实来源

- [ ] **Step 1: 写失败测试 `LoiApplicationDOTest`**，覆盖：
  - `submit_createsSubmitted`（初始 SUBMITTED、approvalRound=0）
  - `accept_requiresSubmittedAndRiskPassed`（风险不通过抛 RISK_FAILED 且状态不变；通过后 ACCEPTED）
  - `startApproval_requiresCreditInfoConfirmed`（未确认抛 ILLEGAL_STATE）
  - `returnedToInitiator_thenRestart_incrementsRoundAndKeepsFlowId`（startApproval→recordApprovalFlowId("F1")→onApprovalReturnedToInitiator→startApproval：approvalRound==2、approvalFlowId 仍为 F1、事件带 round=2）
  - `sendToWorkflow_generatesJobRequestId`（jobRequestId 非空且含 applyNo）
  - `resend_regeneratesJobRequestId`（两次 jobRequestId 不同）
  - `rollback_allowedFromApprovedMcFailedMcReady`（三种源状态均可 → ACCEPTED；SUBMITTED 抛异常）
  - `bookAndIssue_addsLoiIssuedEvent`（事件含 applyNo 与 masterContractNo）
  - `allowedActions_matchesTransitionTable`（按迁移表逐状态断言，含 ISSUED 为空）
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-domain test -Dtest=LoiApplicationDOTest`
- [ ] **Step 3: 实现上述全部类**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-domain test`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(domain): LoiApplicationDO 状态机/迁移表/3 个领域事件/ports"`

### Task 6: infrastructure——持久化（PO/Mapper/RepositoryImpl/schema）

**Files:**
- Create: `scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/persistence/LoiApplicationPO.java`（表 `t_loi_application`：id、apply_no、status、customer_no、customer_name、amount、currency、start_date、end_date、guarantee_type、channel、signing_element_no、margin_account_no、pre_apply_no、master_contract_no、approval_round、approval_flow_id、job_request_id、remark、credit_use、repayment_source、credit_remark、credit_confirmed、create_time、update_time）
- Create: `.../persistence/LoiApplicationMapper.java`（extends BaseMapper<LoiApplicationPO>）
- Create: `.../persistence/LoiApplicationRepositoryImpl.java`（@Repository 实现 port：PO↔DO 映射，值对象平铺列）
- Create: `.../persistence/PreApplicationPO.java`（表 `t_pre_application`：id、channel_code、channel_biz_no、customer_no、customer_name、amount、currency、start_date、end_date、guarantee_type、attachments(逗号分隔 fileUrl)、signing_element_no、status、used_by_apply_no、review_reason；唯一索引 uk_channel_biz(channel_code, channel_biz_no)）
- Create: `.../persistence/PreApplicationMapper.java`、`.../persistence/PreApplicationRepositoryImpl.java`
- Create: `scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/audit/OperationLogPort.java`（`void record(String operatorId, String operatorName, String action, String targetNo, String remark)`）——接口先落地，供本任务 Impl 编译
- Create: `.../persistence/OperationLogPO.java`（表 `t_operation_log`：id、operator_id、operator_name、action、target_no、remark、create_time）、`OperationLogMapper.java`、`OperationLogRepositoryImpl.java`（实现 application 的 `OperationLogPort`）
- Create: `.../persistence/OutboxEventPO.java`（表 `t_domain_event_outbox`：id、event_type、payload(JSON)、status(NEW/SUCCESS/FAILED/DEAD)、retry_count、next_retry_time、last_error、create_time、update_time）、`OutboxEventMapper.java`
- Create: `scfploi-demo-infrastructure/src/test/resources/schema.sql`（上述 5 张表，与 boot 版一致）
- Modify: `scfploi-demo-boot/src/main/resources/schema.sql`（同样 5 张表）
- Test: `.../persistence/LoiApplicationRepositoryImplTest.java`（@MyBatisPlusTest + H2 + 测试 schema）

**Interfaces:**
- Consumes: Task 5 ports 与 DO 结构
- Produces: 表结构 DDL；`OperationLogRepositoryImpl`（实现 application 的 `OperationLogPort`，Task 12 定义接口）；`OutboxEventMapper`（Task 8 用）

- [ ] **Step 1: 写失败测试 `LoiApplicationRepositoryImplTest`**：save 后 findById 字段全等（含 approvalRound/creditConfirmed/值对象平铺列）；findByStatus(MC_GENERATING) 只返回该状态记录
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-infrastructure test -Dtest=LoiApplicationRepositoryImplTest`
- [ ] **Step 3: 实现 PO/Mapper/RepositoryImpl 与两份 schema.sql**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-infrastructure -am test`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(infra): MyBatis-Plus 持久化与 H2 表结构（5 表）"`

### Task 7: infrastructure——外部系统 mock 防腐层（风控/审批流/作业/核心/网银）

**Files:**
- Create: `.../infrastructure/mock/MockRiskSystem.java`（实现 RiskSystemPort；配置 `demo.risk.pass`(默认 true)；ConcurrentHashMap 存结果；check 记录、queryResult 返回）
- Create: `.../infrastructure/mock/MockApprovalSystem.java`（实现 ApprovalSystemPort；startFlow 返回 `flowId=APR-{applyNo}-{round}`；存 ApprovalFlowInfo（四岗：客户经理复核/产品审核/风险审核/放款审核，初始 PENDING）；`@Async`/线程按 `demo.approval.delay-ms`(默认 3000) 后按 `demo.approval.auto-return`(默认 pass) 推演：pass→四岗全 PASSED 并发布 `ApprovalAutoResultEvent`（Spring 事件，类放 application）；toInitiator/toCustomer→发布对应事件；queryFlow 返回节点与意见）
- Create: `.../infrastructure/mock/MockJobSystem.java`（实现 JobSystemPort；submit 记录 jobRequestId；按 `demo.job.delay-ms`(默认 3000) 后按 `demo.job.result`(默认 success) 置 SUCCESS(合同号 `MC-{jobRequestId}`)/FAILED；queryStatus 返回）
- Create: `.../infrastructure/mock/MockCoreSystem.java`（实现 CoreSystemPort；配置 `demo.core.fail`(默认 false)，true 时抛 BusinessException("CORE_BOOK_FAILED")）
- Create: `.../infrastructure/mock/MockEbankNotifier.java`（实现 EbankNotifierPort；notifyIssued 追加到内存 store `EbankNotifyStore`，供测试/演示验证）
- Create: `scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/approval/ApprovalAutoResultEvent.java`（字段：applyNo、flowId、result(PASSED/RETURN_INITIATOR/RETURN_CUSTOMER)、remark）——mock 发布、Task 11 监听
- Test: `.../mock/MockApprovalSystemTest.java`（@SpringBootTest 太重——用纯单元测试 + 注入 ApplicationEventPublisher stub）：startFlow 后 delay=0 配置下事件被发布且 result=PASSED；queryFlow 返回四岗 PASSED 与意见

**Interfaces:**
- Consumes: Task 5 五个 port 签名
- Produces: mock 行为配置项（demo.risk.pass / demo.approval.auto-return / demo.approval.delay-ms / demo.job.result / demo.job.delay-ms / demo.core.fail）；`ApprovalAutoResultEvent`；`EbankNotifyStore`（Task 15 端到端断言用）

- [ ] **Step 1: 写失败测试 `MockApprovalSystemTest`**（用 Spring 的 SimpleApplicationEventPublisher 捕获发布事件）
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-infrastructure test -Dtest=MockApprovalSystemTest`
- [ ] **Step 3: 实现 5 个 mock 与 ApprovalAutoResultEvent**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-infrastructure -am test`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(infra): 外部系统 mock 防腐层（风控/审批流/作业/核心/网银）"`

### Task 8: infrastructure——outbox 可靠投递

**Files:**
- Create: `scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/event/EventPublisher.java`（`void publishAll(List<DomainEvent> events)`）
- Create: `.../application/event/DomainEventHandler.java`（`interface DomainEventHandler<T extends DomainEvent> { void handle(T event); }`）
- Create: `scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/event/OutboxEventPublisher.java`（@Component 实现 EventPublisher：事件序列化为 `event_type`=类名、payload=JSON，插入 t_domain_event_outbox；**必须与业务同事务**——在 @Transactional 用例内被调用）
- Create: `.../infrastructure/event/OutboxDispatcher.java`（@Component；`@Scheduled(fixedDelayString = "${demo.outbox.dispatch-interval-ms:5000}")`；加载 status=NEW 且 next_retry_time<=now → 按 event_type 从 Spring 容器找 DomainEventHandler（ApplicationContext.getBeansOfType + supports 判断）→ 逐个 handle → 全部成功置 SUCCESS；任一失败：retry_count+1、next_retry_time=now+2^retry_count 秒；retry_count>=5 置 DEAD；公开 `int dispatchOnce()` 供测试直接调用）
- Test: `.../event/OutboxDispatcherTest.java`（@SpringBootTest(classes=最小切片) 或单元测试 + fake mapper）：发布 1 条事件 → dispatchOnce → handler 被调一次且状态 SUCCESS；handler 抛异常 → retry_count=1、状态 NEW；连续失败 5 次 → DEAD；同一条 NEW 事件 dispatchOnce 两次不会重复执行（SUCCESS 后跳过）

**Interfaces:**
- Consumes: Task 6 `OutboxEventMapper`；application 的 DomainEventHandler 由 Task 11 提供
- Produces: `EventPublisher.publishAll`、`OutboxDispatcher.dispatchOnce()`；`demo.outbox.dispatch-interval-ms` 配置项

- [ ] **Step 1: 写失败测试 `OutboxDispatcherTest`**（测试内自建一个记录型 DomainEventHandler stub）
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-infrastructure test -Dtest=OutboxDispatcherTest`
- [ ] **Step 3: 实现 EventPublisher/OutboxEventPublisher/OutboxDispatcher**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-infrastructure -am test`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(infra): outbox 事件发布/调度/重试/死信"`

### Task 9: application——L601 三板斧管道 + 背景审核用例

**Files:**
- Create: `scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/channel/StandardPreApplyCommand.java`（channelCode、channelBizNo、customer、amount、period、guaranteeType、attachments、signingElementNo）
- Create: `.../application/channel/ChannelPreApplyAdapter.java`：`String channelCode()`、`StandardPreApplyCommand normalize(L601RequestDTO raw)`（默认实现为标准字段直映，差异渠道重写）
- Create: `.../application/channel/ChannelResolver.java`（@Component；构造注入 List<ChannelPreApplyAdapter> → Map；`ChannelPreApplyAdapter resolve(String channelCode)`，未注册抛 BusinessException("CHANNEL_UNSUPPORTED")）
- Create: `.../application/channel/ChannelExtPoint.java`（`default void beforeSave(StandardPreApplyContext ctx) {}`、`default void afterCreated(PreApplicationDO p) {}`）
- Create: `.../application/channel/StandardPreApplyContext.java`（command、Map<String,Object> ext）
- Create: `.../application/channel/StandardPreApplyPipeline.java`（@Component）：
  `PreApplyResultDTO execute(L601RequestDTO raw)`：
  1. resolve 适配器 → normalize
  2. `preApplicationRepository.findByChannelBizNo(channelCode, channelBizNo)`：
     - 不存在 → 新推：extPoint.beforeSave → `PreApplicationDO.apply(...)` → save → afterCreated → 返回(preApplyNo, PENDING_CONFIRM)
     - RETURNED → `repush(...)` → save → 返回
     - PENDING_CONFIRM → 抛 DUPLICATE_PUSH
     - CONFIRMED/USED → 抛 ILLEGAL_STATE（"已确认/已使用不允许重推"）
- Create: `.../application/channel/PreApplyResultDTO.java`（preApplyNo、status）
- Create: `.../application/preapply/ReviewPreApplicationService.java`：`void review(String preApplyNo, Operator op, boolean pass, String reason)`（load → reviewPassed/reviewRejected → save → 审计）
- Create: `scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/channel/ChannelAAdapter.java`（@Component；body 取 amount/currency/startDate/endDate/guaranteeType/customerNo/customerName/signingElementNo/attachments[fileUrl 列表]）
- Create: `.../channel/ChannelBAdapter.java`（金额单位分 amtInFen → Money；日期 yyyyMMdd startDateStr/endDateStr → LocalDate；附件 attachments[url] 字段名不同）
- Create: `.../channel/ChannelCAdapter.java`（同 A；另有 tradeMode 字段）
- Create: `.../channel/ChannelCExtPoint.java`（@Component 实现 ChannelExtPoint，仅对 CHANNEL_C 生效：beforeSave 校验 tradeMode 必填，缺失抛 BusinessException("TRADE_MODE_REQUIRED")；把 tradeMode 塞进 ctx.ext）
- Test: `.../application/channel/StandardPreApplyPipelineTest.java`（application 测试内自建**测试用 fake 适配器**（fakeA 直映、fakeB 模拟单位/日期差异）+ fake ext point + fake repository——application 模块看不到 infrastructure 的真实适配器）
- Test: `scfploi-demo-infrastructure/src/test/java/com/scf/ploi/demo/infrastructure/channel/ChannelAdapterTest.java`（真实 ChannelAAdapter/ChannelBAdapter/ChannelCAdapter/ChannelCExtPoint：B 的分→元、yyyyMMdd→LocalDate 转换；C 缺 tradeMode 抛 TRADE_MODE_REQUIRED）

**Interfaces:**
- Consumes: Task 4 PreApplicationDO/Repository；Task 2 L601RequestDTO
- Produces: `StandardPreApplyPipeline.execute`、`ReviewPreApplicationService.review`——Task 13 controller 依赖

- [ ] **Step 1: 写失败测试**（管道测试放 application、适配器测试放 infrastructure，两个模块各跑各的）：
  - `StandardPreApplyPipelineTest`：`channelA_createsPendingConfirm`、`channelB_convertsFenAndDate`（fakeB 模拟：amtInFen=100000 → amount=1000.00）、`extPoint_beforeSave_invoked`、`repush_fromReturned_backToPendingConfirm`、`repush_confirmed_throws`（**Review Focus #1**）、`push_duplicatePendingConfirm_throws`
  - `ChannelAdapterTest`（infrastructure）：`channelB_convertsFenAndDate`（真实 B 适配器）、`channelC_missingTradeMode_throws`（扩展点生效）
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-application test -Dtest=StandardPreApplyPipelineTest` 与 `mvn -q -pl scfploi-demo-infrastructure test -Dtest=ChannelAdapterTest`
Expected: 均 FAIL
- [ ] **Step 3: 实现管道/适配器/扩展点/背景审核用例**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-application -am test` 与 `mvn -q -pl scfploi-demo-infrastructure -am test`
Expected: 均 PASS
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(app): L601 三板斧管道（A/B/C 适配器+扩展点）与背景审核用例"`

### Task 10: application——正式申请 / 受理 / 详情确认用例

**Files:**
- Create: `.../application/loi/SubmitLoiApplicationService.java`：`LoiApplyId submit(SubmitLoiApplicationRequestDTO req)`：
  1. preApplyNo 非空时：load 预申请、guard 状态==CONFIRMED、guard 客户号一致（否则 CUSTOMER_MISMATCH）→ `markUsed(applyNo)` → save（同一事务）
  2. `SigningElementAppService.exists(signingElementNo)` 为 false 抛 SIGNING_ELEMENT_MISSING
  3. `LoiApplicationDO.submit(...)` → save → 审计（action=SUBMIT）
- Create: `.../application/loi/AcceptLoiApplicationService.java`：`void accept(String applyNo, Operator op)`：
  1. load → `RiskSystemPort.check(...)` → 不通过抛 RISK_FAILED（**状态不动，可再次受理**）
  2. `MarginAppService.openAndDeposit(accountNo, customerName, amount, currency)`（失败抛 MARGIN_FAILED，状态不动）
  3. `aggregate.accept(op, riskResult)` → save → 审计（action=ACCEPT）
- Create: `.../application/loi/ConfirmCreditInfoService.java`：`void confirm(String applyNo, Operator op, SupplementaryCreditInfo info)`（load → confirmCreditInfo → save → 审计 action=CONFIRM_CREDIT_INFO）
- Create: `.../application/audit/OperationLogService.java`（薄封装 OperationLogPort）
- Test: `.../application/loi/SubmitLoiApplicationServiceTest.java`、`AcceptLoiApplicationServiceTest.java`（Mockito mock ports/repo/general app service）

**Interfaces:**
- Consumes: Task 5 聚合与 ports；Task 3 `SigningElementAppService.exists`、`MarginAppService.openAndDeposit`；Task 8 `EventPublisher`（submit/accept 无事件，仅审计）
- Produces: 三个用例签名 + `OperationLogPort`（Task 6 已实现 Impl）——Task 13 依赖

- [ ] **Step 1: 写失败测试**
  - `SubmitLoiApplicationServiceTest`：带 preApplyNo 提交 → 预申请变 USED 且 usedByApplyNo 回填；预申请非 CONFIRMED 提交 → ILLEGAL_STATE；客户号不一致 → CUSTOMER_MISMATCH；签约要素不存在 → SIGNING_ELEMENT_MISSING；不带 preApplyNo（网银版直客）→ 正常创建
  - `AcceptLoiApplicationServiceTest`：风控通过+中台成功 → ACCEPTED；**风控不通过 → RISK_FAILED 且聚合状态仍 SUBMITTED（Review Focus #4）**；中台抛异常 → MARGIN_FAILED 且状态不变；重复受理（已 ACCEPTED）→ ILLEGAL_STATE
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-application test -Dtest=SubmitLoiApplicationServiceTest,AcceptLoiApplicationServiceTest`
- [ ] **Step 3: 实现三个用例 + 审计接口**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-application -am test`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(app): 正式申请/受理/详情确认用例与审计"`

### Task 11: application——审批/作业/下柜/回滚/定时检查用例 + 3 个事件处理器

**Files:**
- Create: `.../application/loi/StartApprovalService.java`：`void start(String applyNo, Operator op)`（load → startApproval → save → `publishAll(popEvents())` → 审计 action=START_APPROVAL）
- Create: `.../application/loi/HandleApprovalCallbackService.java`：`void handle(String applyNo, ApprovalCallbackRequestDTO req)`（load → 按 result 分发 onApprovalPassed/onApprovalReturnedToInitiator/onApprovalReturnedToCustomer + recordApprovalFlowId(flowId) → save → 审计）
- Create: `.../application/loi/SendToWorkflowService.java`：`void send(String applyNo, Operator op)`、`.../application/loi/ResendToWorkflowService.java`：`void resend(String applyNo, Operator op)`（load → sendToWorkflow/resendToWorkflow → save → publishAll → 审计）
- Create: `.../application/loi/RollbackToAcceptService.java`：`void rollback(String applyNo, Operator op, String remark)`
- Create: `.../application/loi/BookAndIssueService.java`：`void bookAndIssue(String applyNo, Operator op)`（load → `CoreSystemPort.bookAndIssue(...)`（失败抛 CORE_BOOK_FAILED 状态不动）→ `bookAndIssue(op)` → save → publishAll → 审计）
- Create: `.../application/loi/CheckMasterContractService.java`：`int checkAll()`（`repository.findByStatus(MC_GENERATING)` → 逐笔 `JobSystemPort.queryStatus` → onMasterContractGenerated/onMasterContractFailed → save → 审计 action=CHECK_CONTRACT, operator=system()；返回处理笔数）
- Create: `.../application/event/handler/ApprovalStartedHandler.java`（implements DomainEventHandler<LoiApprovalStartedEvent>）：
  `handle`：load 聚合 → 若 `approvalRound == event.approvalRound && approvalFlowId != null` 则跳过（幂等）→ `ApprovalSystemPort.startFlow(applyNo, round)` 得 flowId → `recordApprovalFlowId(flowId)` → save
- Create: `.../application/event/handler/MasterContractRequestedHandler.java`：幂等键 jobRequestId（聚合当前 jobRequestId==event.jobRequestId 且已提交标记？——实现方式：聚合新增 `boolean jobSubmitted`，submit 成功后置 true；resend 重新生成 id 时重置 false）→ 否则 `JobSystemPort.submit(...)` → 置标记 → save
- Create: `.../application/event/handler/LoiIssuedHandler.java`：`EbankNotifierPort.notifyIssued(applyNo)`（幂等：notify 前查 EbankNotifyStore 是否已有同 applyNo 记录）
- Create: `.../application/approval/ApprovalAutoResultListener.java`（@EventListener 监听 ApprovalAutoResultEvent → HandleApprovalCallbackService.handle）
- Modify: Task 5 `LoiApplicationDO`：新增 `boolean jobSubmitted` 字段与对应 getter（sendToWorkflow 置 false，handler submit 成功后置 true）
- Test: `.../application/event/handler/ApprovalStartedHandlerTest.java`、`MasterContractRequestedHandlerTest.java`；`.../application/loi/CheckMasterContractServiceTest.java`

**Interfaces:**
- Consumes: Task 5/7/8/10 全部产物；Task 7 `ApprovalAutoResultEvent`
- Produces: 上述用例签名与 3 个 handler——Task 13/15 依赖

- [ ] **Step 1: 写失败测试**
  - `ApprovalStartedHandlerTest`：首次 handle → port 被调、flowId 回填、保存；**同轮重投（事件 round==聚合 round 且 flowId 已存在）→ port 不再调用（Review Focus #2/#3）**；退回后新一轮（round+1）→ port 再次调用
  - `MasterContractRequestedHandlerTest`：首次 → submit 被调且 jobSubmitted=true；同 jobRequestId 重投 → 不再调用
  - `CheckMasterContractServiceTest`：MC_GENERATING 且查询 SUCCESS → MC_READY + 合同号回填；查询 FAILED → MC_FAILED；**MC_FAILED 状态不被 checkAll 再次处理（Review Focus #5）**
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-application test -Dtest=ApprovalStartedHandlerTest,MasterContractRequestedHandlerTest,CheckMasterContractServiceTest`
- [ ] **Step 3: 实现上述用例/handler/listener，并为 LoiApplicationDO 补 jobSubmitted**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-application -am test`（再跑 `mvn -q -pl scfploi-demo-domain test` 确认聚合修改无回归）
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(app): 审批/作业/下柜/回滚/定时检查用例与事件处理器（幂等）"`

### Task 12: application + infrastructure——读模型（8 页签 VO / actions / 列表）

**Files:**
- Create: `scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/query/LoiQueryService.java`：
  - `LoiDetailVO detail(String applyNo)`
  - `List<LoiListVO> list()`
  - `List<ActionVO> actionsOf(String applyNo)`（load 聚合 → `LoiApplicationDO.allowedActions(status)` → 每个 ApplyAction 附 action 名/HTTP 路径/角色）
  - `List<PreApplyListVO> preApplyList()`
- Create: `.../application/query/vo/LoiDetailVO.java`（按 spec §12 八区块：basic/creditLimit/guaranty/riskResult/flows/creditInfo/approval/masterContract，每区块一个小 VO：BasicInfoVO、CreditLimitVO、GuarantyVO、RiskResultVO、FlowItemVO、CreditInfoVO、ApprovalInfoVO(nodes+opinions)、MasterContractVO）
- Create: `.../application/query/vo/LoiListVO.java`（applyNo、status、customerName、amount、createTime）、`.../application/query/vo/ActionVO.java`（action、httpPath、role）、`.../application/query/vo/PreApplyListVO.java`
- Create: `scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/query/LoiQueryServiceImpl.java`（@Service 实现 LoiQueryService）：
  - detail：mapper 查 LoiApplicationPO/PreApplicationPO（关联额度/担保取签约要素，经 general `SigningElementAppService.parties`）→ 组 VO；riskResult 经 `RiskSystemPort.queryResult`；approval 经 `ApprovalSystemPort.queryFlow`；flows 查 t_operation_log + MarginPlatformCallStore（mock 中台调用流水）
  - list/preApplyList：mapper 直查
- Test: `.../query/LoiQueryServiceImplTest.java`（Mockito mock ports，断言八区块组装来源正确）

**Interfaces:**
- Consumes: Task 5/6/7/10/11 产物
- Produces: `LoiQueryService` 签名 + VO 结构——Task 13 依赖

- [ ] **Step 1: 写失败测试 `LoiQueryServiceImplTest`**：detail 组装断言（basic 来自 PO、approval 来自 queryFlow、flows 含审计与中台流水）；actionsOf 断言（ACCEPTED 状态返回 [CONFIRM_CREDIT_INFO, START_APPROVAL] 两个 ActionVO 且 httpPath 正确）
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-infrastructure test -Dtest=LoiQueryServiceImplTest`
- [ ] **Step 3: 实现接口/VO/实现类**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-infrastructure -am test`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(app): 读模型（八页签 VO/可用动作/列表查询）"`

### Task 13: adapter——Controllers + 角色 AOP + 定时任务

**Files:**
- Create: `scfploi-demo-adapter/src/main/java/com/scf/ploi/demo/adapter/aop/RequireRoleAspect.java`（@Aspect @Component；@Around("@annotation(com.scf.ploi.demo.api.role.RequireRole)")；从请求头 X-OPERATOR-ID/X-OPERATOR-NAME/X-ROLE 构造 Operator；角色不在注解列表 → 抛 ForbiddenException（adapter 内异常类）；operator 放入 ThreadLocal/方法参数：用例签名已带 Operator，controller 直接读取 header 组装）
  - 简化实现：AOP 只做角色校验（读 header X-ROLE 与注解比对，不符返回 403 ApiResponse）；Operator 由 controller 从 header 组装后传给用例
- Create: `.../adapter/controller/LoiPreApplicationController.java`：
  - `POST /loi/pre-apply`（无角色，渠道系统）→ pipeline.execute → ApiResponse<PreApplyResultDTO>
  - `POST /loi/pre-applications/{no}/review`（@RequireRole(CUSTOMER_MANAGER)）
  - `GET /loi-pre-applications` → preApplyList
- Create: `.../adapter/controller/LoiApplicationController.java`：
  - `POST /loi-applications`（网银/直连入站，无角色）
  - `POST /loi-applications/{id}/accept`（@RequireRole）
  - `PUT /loi-applications/{id}/credit-info`（@RequireRole）
  - `POST /loi-applications/{id}/approval`（@RequireRole）
  - `POST /loi-applications/{id}/approval-result`（审批流系统回执，无角色）
  - `POST /loi-applications/{id}/master-contract`（@RequireRole）
  - `POST /loi-applications/{id}/master-contract/resend`（@RequireRole）
  - `POST /loi-applications/{id}/rollback`（@RequireRole）
  - `POST /loi-applications/{id}/book-issue`（@RequireRole）
  - `GET /loi-applications`、`GET /loi-applications/{id}/detail`、`GET /loi-applications/{id}/actions`
- Create: `.../adapter/controller/GlobalExceptionHandler.java`（BusinessException → ApiResponse(code=BUSINESS_ERROR, message)；ForbiddenException → 403）
- Create: `.../adapter/scheduler/CheckMasterContractJob.java`（@Component @Scheduled(fixedDelayString="${demo.job.check-interval-ms:30000}") → CheckMasterContractService.checkAll()）
- Test: `.../adapter/controller/LoiApplicationControllerTest.java`（`@WebMvcTest` + `@Import(RequireRoleAspect)` + `@MockBean` 各用例服务；MockMvc）：accept 带 X-ROLE=CUSTOMER_MANAGER 头 → 200；无头/错角色 → 403；`GET /loi-applications/{id}/actions` 返回 ACCEPTED 对应两个动作

**Interfaces:**
- Consumes: Task 2/9/10/11/12 全部签名
- Produces: 全部 REST 端点（spec §7.1 接口地图）

- [ ] **Step 1: 写失败测试 `LoiApplicationControllerTest`**（MockMvc：角色通过/拒绝/actions 路径）
- [ ] **Step 2: 运行确认失败**
Run: `mvn -q -pl scfploi-demo-adapter test -Dtest=LoiApplicationControllerTest`
- [ ] **Step 3: 实现 controllers/AOP/异常处理/定时任务**
- [ ] **Step 4: 运行确认通过**
Run: `mvn -q -pl scfploi-demo-adapter -am test`
- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(adapter): REST 端点全集/角色 AOP/定时任务"`

### Task 14: scfpbill-demo stub（票据复用 general 演示）

**Files:**
- Create: `scfpbill-demo/src/main/java/com/scf/bill/demo/adapter/BillMarginController.java`：
  - `POST /bill/margin/open-deposit`（@RequireRole(CUSTOMER_MANAGER)；body：accountNo/customerName/amount/currency）→ `MarginAppService.openAndDeposit(...)` → ApiResponse（演示票据产品复用 general 同一份保证金逻辑，注释注明"票据自己的编排留在本产品"）
- Test: `.../adapter/BillMarginControllerTest.java`（MockMvc + Mockito 断言调用了 MarginAppService）

**Interfaces:**
- Consumes: Task 3 `MarginAppService`
- Produces: 共性下沉的活证据（README 引用）

- [ ] **Step 1: 写失败测试**；- [ ] **Step 2: 运行确认失败**（`mvn -q -pl scfpbill-demo test -Dtest=BillMarginControllerTest`）；- [ ] **Step 3: 实现**；- [ ] **Step 4: 运行确认通过**（`mvn -q -pl scfpbill-demo -am test`）；- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(bill): 票据 stub 复用 general 保证金逻辑"`

### Task 15: boot 装配 + 端到端集成测试 + 演示脚本

**Files:**
- Modify: `scfploi-demo-boot/src/main/resources/application.yml`：补 mock 配置默认值（demo.risk.pass=true、demo.approval.auto-return=pass、demo.approval.delay-ms=3000、demo.job.result=success、demo.job.delay-ms=3000、demo.core.fail=false、demo.margin.fail=false、demo.outbox.dispatch-interval-ms=5000、demo.job.check-interval-ms=30000）；`@EnableScheduling`（ScfploiDemoApplication 加注解）
- Modify: `scfploi-demo-boot/src/main/resources/schema.sql`（已有）+ `data.sql`（预留，可不填）
- Create: `scfploi-demo-boot/src/test/java/com/scf/ploi/demo/boot/LoiFullFlowIT.java`（@SpringBootTest，直接注入用例服务串联，demo.approval.delay-ms=0、demo.job.delay-ms=0；**mock 审批流自动通过是异步线程，IT 内用轮询等待 helper `awaitStatus(applyNo, expected, timeoutMs=5000)` 而非 sleep 固定时长**）：
  - 主链路断言：维护签约要素 → 渠道A预申请 → 背景审核通过 → 网银正式申请（带 preApplyNo）→ 预申请状态 USED → 受理 → 确认信贷信息 → 发起审批 → awaitStatus(APPROVED) → 发送作业 → 调 CheckMasterContractService.checkAll → MC_READY + 合同号 → 下柜 → ISSUED + EbankNotifyStore 有记录（outbox 已投递 LoiIssued）
  - 分支断言：渠道重推已确认报错；风控失败后仍可再次受理；审批退回发起人后轮次+1 重新走通
- Create: `scripts/demo.http`（README 引用的完整演示序列：7 环节 + 4 个分支的 HTTP 请求，含 X-OPERATOR-* / X-ROLE 头示例）

**Interfaces:**
- Consumes: 全部模块
- Produces: 可运行系统 + 演示脚本

- [ ] **Step 1: 写失败测试 `LoiFullFlowIT`**；- [ ] **Step 2: 运行确认失败**（`mvn -q -pl scfploi-demo-boot test -Dtest=LoiFullFlowIT`）；- [ ] **Step 3: 实现装配与 demo.http**；- [ ] **Step 4: 运行确认通过**（`mvn -q test` 全量 + `mvn -q -pl scfploi-demo-boot test -Dtest=LoiFullFlowIT`）；- [ ] **Step 5: Commit**
`git add -A && git commit -m "feat(boot): 装配/端到端集成测试/演示脚本"`

### Task 16: README（给领导）+ 实施指南（给同事）

**Files:**
- Create: `README.md`（spec §14.2 六章：现状三痛点图 → 目标架构总览（上下文图/模块图/分层职责）→ 三板斧管道图（改造前后对比）→ 状态机图（附录 A 两张）→ 关键机制（outbox/防腐层/定时任务改用例/读模型/权限集中/actions 编排权）→ 演示路径与收益对照；另附：如何运行（mvn spring-boot:run）、demo.http 使用、H2 控制台地址）
- Create: `docs/implementation-guide.md`（spec §14.3 五节 + 评审补充：票据 CRUD 双写→切流→下线；general 同库首期与微服务化补偿策略；开户入金幂等键"保证金账号+申请号"与失败补偿；审批流/作业幂等替代做法；聚合并发乐观锁版本号、事件 handler 幂等清单）

**Interfaces:**
- Consumes: 全部任务产物；spec 附录 A/B 图表

- [ ] **Step 1: 写 README.md**（架构图用 ASCII/文字图，状态机图直接取自 spec 附录 A）
- [ ] **Step 2: 写 implementation-guide.md**
- [ ] **Step 3: 通读校验**（README 中每个接口/状态/机制与代码一致；运行指引实际可执行）
- [ ] **Step 4: Commit**
`git add -A && git commit -m "docs: README（领导版）与实施指南（同事版）"`
