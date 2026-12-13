# scfploi 保函产品 DDD 重构 —— 主干 DEMO 设计方案

- 日期：2026-12-05
- 状态：待评审
- 关联交付物：`scfploi-ddd-demo/`（可运行 DEMO）、`README.md`（给领导讲架构）、`docs/implementation-guide.md`（给同事讲生产落地，随 DEMO 编写）

---

## 1. 意图与背景

### 1.1 现状痛点（已与业务方共识）

1. **业务总体把控缺失**：入口散落在 scfploi-adapter 各 controller 中，单看代码无法了解保函产品全流程有哪些能力、状态如何流转，只有熟悉的人才知道。
2. **L601 大量 if-else**：同一交易内散列各接入方差异逻辑，一方需求变化就要改动共享类，影响面大。
3. **跨产品共性重复开发**：保证金开立保函/票据各一套；签约要素与票据共用表结构但增删改查各自实现。
4. 长流程失败处理缺失：跨风控、审批流、作业、核心多个系统的重试/补偿/人工介入规则散落各处，无显式定义。
5. 定时任务直接驱动业务："监听状态→查作业系统→改状态"耦合在定时任务里。
6. 外部系统入站无统一防腐层：合同中心、网银、作业系统的入站数据映射各写各的。
7. 领域事件缺失：副作用与主流程同步耦合（生产上"开立成功通知网银"这类通知需要可靠投递）。
8. 共享表 = 共享数据库集成：签约要素表被两个产品直接读写，所有权不明。
9. 查询场景撑胖聚合：详情页 7~8 个页签字段全部堆在开立申请上。
10. 岗位权限校验散落：各 controller 各自校验角色，易漏。

### 1.2 本次交付物

| 交付物 | 读者 | 目的 |
|---|---|---|
| 可运行 DEMO（Spring Boot + H2，零外部依赖） | 同事 | 展示重构后架构的完整骨架与每个机制的写法 |
| README.md | 领导 | 讲解架构思路：痛点→方案→收益 |
| docs/implementation-guide.md | 同事 | 生产落地的具体做法与迁移策略 |
| 本设计文档 | 评审 | DEMO 的完整依据 |

### 1.3 领导"三板斧"（L601 多渠道接入的既定方针）

- **前置层**：接口层组装 L601 请求命令，保留原始单位。应用层提供渠道策略，供标准命令工厂解释同名字段的语义差异。
- **标准层**：产品内的标准业务规则（幂等检查、标准校验、状态机、落库），所有渠道同一条路径；
- **编排层**：标准流程预留扩展点，个别渠道的个性化需求以插件形式挂载，默认空实现。

---

## 2. 目标 / 非目标 / 反目标

### 2.1 目标

1. 用充血聚合 + 手写状态机显式管理保函开立全流程的状态流转，任何人打开 domain 包即可读懂产品能力；
2. 用"三板斧"管道重构 L601，演示渠道差异吸收与个性化扩展点机制；
3. 演示跨产品共性逻辑下沉（签约要素、保证金开立），给出共享上下文方案；
4. 演示领域事件（outbox 可靠投递）、防腐层、定时任务改用例、读模型、角色权限等配套机制；
5. DEMO 全流程可运行：从签约要素维护到已开立终态，含失败/退回/回滚分支。

### 2.2 非目标

- 不重构 scfpbill 及其他产品（仅以 bill stub 演示复用方式）；
- 不动生产代码，不输出生产库表迁移方案细节；
- 不引入重框架（Spring Statemachine、流程引擎、消息中间件）；
- 外部系统全部 mock，不做真实对接；
- 不做前端页面（以 REST 接口 + 演示脚本呈现）；
- 影像归档由网银侧完成，我方系统无归档动作（业务确认），DEMO 不含影像系统。

### 2.3 反目标（做成这样即为失败）

- 不允许业务规则泄露到 adapter / infrastructure；
- 不允许"新瓶装旧酒"：service 里堆业务逻辑、实体只有 getter/setter 的贫血模型；
- 不允许为堆砌模式增加与业务无关的复杂度。

---

## 3. 约束

- **技术栈**：Java 8、Spring Boot 2.7.x、MyBatis(-Plus)、Maven 多模块（生产同栈，ORM 已确认为 MyBatis/MyBatis-Plus）；
- DEMO 数据库用 H2 内存库，演示零外部依赖；
- 审批流系统为**行内自有系统**，四岗审批在 DEMO 中只建模三态（审批中/通过/退回），不按岗建状态；
- 生产交易入口命名约定保留（如 L601）；
- 状态机业务规则以 2026-12-05 与业务方确认的 v2 版为准（附录 A）。

---

## 4. 方案对比与选型

| 决策点 | 备选 | 结论与理由 |
|---|---|---|
| 状态机实现 | ① 手写：状态枚举 + 聚合内 guard 迁移 + 静态迁移表 ② Spring Statemachine ③ Squirrel | **① 手写**。零依赖、同事一眼看懂、与充血聚合风格一致；② 配置重、学习成本高、状态对象外置与聚合内聚相冲突；③ 引入第三方库收益有限 |
| L601 插件机制 | ① Spring 组件注册表（渠道业务处理器和通知动作按接入方编码独立分发） ② Java SPI(ServiceLoader) ③ 全链路责任链 | **① 注册表**。天然融入 Spring 容器、可注入依赖、扩展点粒度可控；② 配置文件注册与现有框架集成别扭、生命周期管理弱；③ 过度设计、链路难控 |
| 模块结构 | ① 镜像 scfploi：adapter/api/application/domain/infrastructure/general/boot 多模块 ② 单模块分包 | **① 镜像**。同事可直接对照真实工程结构落地，模块边界即依赖规则的教学 |
| 事件机制 | ① outbox 简化版（事件落表同事务 + 后台调度重试） ② 纯同步 @EventListener ③ 直接上 MQ | **① outbox 为主**。生产可靠投递的正确形态；② 丢失不可重试，仅内部场景可用；③ DEMO 无中间件依赖，生产可平滑替换为 MQ（接口不变） |
| 预申请与开立申请的关系 | ① 两个聚合（PreApplication 生命周期：待确认→已确认→已使用；LoiApplication：已提交至银行→已开立） ② 一个聚合两段状态 | **① 两个聚合**。业务明确"网银正式申请到达后预申请变已使用"，是两条记录、引用关系；一个聚合会把两段生命周期搅在一起 |
| general 定位 | ① 工具类公共服务（scfp-general 现状） ② 独立限界上下文（有所有权、有边界、有应用服务） | **② 限界上下文**。共性复用的前提是"谁能改它"有唯一答案；工具类式公共包会再次退化为谁都用、谁都不负责 |

---

## 5. 总体架构

### 5.1 限界上下文

```
┌───────────────────────────── 保函开立上下文 (scfploi-*) ─────────────────────────────┐
│  PreApplication(三方预申请)   LoiApplication(开立申请, 核心聚合)                         │
│  用例：L601管道/背景审核/受理/详情确认/审批/作业/下柜/回滚/定时检查                        │
└──────────────────────┬──────────────────────────────────────┬────────────────────────┘
                       │ 引用(只存编号)                          │ 防腐层(port+adapter)
        ┌──────────────▼──────────────┐     ┌──────────────────▼───────────────────────┐
        │ 签约公共上下文 (general 模块) │     │ 外部系统：审批流(自有)/作业/核心/风控/网银/合同中心 │
        │ SigningElement 签约要素      │     │ 每系统一个 ACL + 独立 DTO，边界处翻译成领域模型    │
        │ MarginAccount 保证金账户     │     └──────────────────────────────────────────────┘
        └──────────────▲──────────────┘
        ┌──────────────┴──────────────┐
        │ 票据上下文 (demo-bill stub)  │  仅演示复用 general 的保证金开立/签约要素能力
        └─────────────────────────────┘
```

### 5.2 模块划分与依赖规则

| 模块 | 职责 | 依赖 |
|---|---|---|
| `scfploi-demo-adapter` | controller（前端）、esb（L601 入站）、scheduler（定时任务） | application、api |
| `scfploi-demo-api` | 对外契约：入站报文 DTO、REST 请求/响应 DTO、feign 接口定义 | 无（纯契约） |
| `scfploi-demo-application` | 用例编排（每用例一方法）、领域事件处理器、L601 扩展点接口与编排 | domain、api、general |
| `scfploi-demo-domain` | PreApplication/LoiApplication 聚合、值对象、领域事件、状态机、仓库接口（port）、外部系统接口（port） | 无 |
| `scfploi-demo-infrastructure` | MyBatis-Plus 仓库实现、外部系统防腐层与 mock 实现、outbox 投递器、渠道适配器实现、读模型查询实现 | domain、application、general |
| `scfploi-demo-general` | 签约公共上下文（自包含小上下文：签约要素 + 保证金账户的 domain/app/infra/adapter） | api（仅角色枚举等纯契约） |
| `scfploi-demo-boot` | 启动类、配置、H2 初始化、演示脚本数据 | 全部 |
| `scfpbill-demo`（stub） | 票据产品 stub：一个用例复用 general 的保证金开立能力，演示共性下沉 | general、api |

**依赖方向规则**：domain 不依赖任何模块；application 依赖 domain/api/general；infrastructure 实现 domain 的 port 与 application 定义的渠道适配器/扩展点/投递器/查询服务接口（**允许依赖 application，这是既定折中**，因为 L601 管道与事件处理器注册表定义在 application）；adapter 只依赖 application/api；任何模块不得反向依赖 boot。

### 5.3 分层职责

| 层 | 做什么 | 不做什么 |
|---|---|---|
| adapter | 报文转换、角色校验（AOP）、调用例 | 不写业务规则、不直接操作聚合/仓库 |
| application | 用例编排：加载聚合→外呼系统→聚合动作→保存→发事件；事件处理器；扩展点编排 | 不写领域规则（guard 在聚合内） |
| domain | 聚合、值对象、状态机、领域事件、仓库/外部系统接口定义 | 不碰 IO、不依赖框架 |
| infrastructure | 持久化、ACL、渠道适配器、outbox 投递 | 不做业务判断 |

### 5.4 命名约定（对齐生产习惯）

| DDD 角色 | 命名 | 位置 | 说明 |
|---|---|---|---|
| 聚合根（带状态机行为） | `XxxDO` | domain | 对应生产 DO 习惯：`LoiApplicationDO`、`PreApplicationDO`、`SigningElementDO`、`MarginAccountDO` |
| 领域值对象 | 语义命名（`Money`、`DateRange`、`CustomerInfo`…） | domain | ⚠️ 生产"VO=视图对象"与 DDD"值对象"重名，领域值对象**不叫** XxxVO |
| 领域事件 | `XxxEvent` | domain | `LoiIssuedEvent`、`LoiApprovalStartedEvent` |
| 领域服务 | `XxxDomainService` | domain / general | `MarginAccountDomainService` |
| 仓库接口 / 实现 | `XxxRepository` / `XxxRepositoryImpl` | domain / infrastructure | |
| 持久化对象 | `XxxPO` | infrastructure | `LoiApplicationPO`、`OutboxEventPO`、`OperationLogPO` |
| REST/入站报文 | `XxxDTO`（请求/响应分列） | api | 网银/渠道/审批流报文 |
| 读模型 | `XxxVO` | application（接口）+ infrastructure（实现） | `LoiDetailVO` 按页签分区块 |
| 应用服务（用例） | `XxxService` | application | 一用例一方法：`LoiAcceptService` 等 |
| Controller | `XxxController` | adapter | 资源+动词子路径 |
| 包名 | `com.scf.ploi.*`（DEMO 占位） | — | 生产包名未提供，落地时全局替换 |

---

## 6. 领域模型

### 6.1 PreApplication 聚合（三方预申请）

```
[待确认 PENDING_CONFIRM] ──背景审核通过──> [已确认 CONFIRMED] ──正式申请到达──> [已使用 USED] ✓
        │
        │ 背景审核驳回
        ▼
[已退回 RETURNED] ──渠道重新推送──> (回到待确认)
```

- 字段：id（预申请号）、channelCode（接入方编码）、channelBizNo（渠道业务流水号，幂等键）、客户信息、保函要素（金额/期限/类型）、附件清单、签约要素引用、状态、审核意见；
- **guard 规则**：
  - 背景审核通过/驳回：仅 PENDING_CONFIRM；
  - 渠道重新推送：仅 RETURNED 允许（回到 PENDING_CONFIRM）；**CONFIRMED 不允许重推，直接报错**；PENDING_CONFIRM 重推视为重复推送报错（假设，待确认）；
  - 标记已使用：仅 CONFIRMED。

### 6.2 LoiApplication 聚合（开立申请，核心聚合根）

```java
public class LoiApplication {
    private LoiApplyId id;                 // 申请编号
    private ApplyStatus status;            // 状态机当前状态
    private CustomerInfo customer;         // 客户信息（值对象）
    private Money amount;                  // 金额（值对象）
    private DateRange validPeriod;         // 期限（值对象）
    private String guaranteeType;          // 保函类型
    private Channel channel;               // 来源渠道
    private SigningElementRef signingElement;   // 签约要素引用（只存编号）
    private MarginAccountRef marginAccount;     // 保证金账户引用（只存账号；网银签约时由网银预开、随正式报文传入）
    private String preApplyNo;             // 三方预申请引用（网银版为空）
    private SupplementaryCreditInfo creditInfo; // 补充信贷信息（值对象，详情页录入）
    private String masterContractNo;       // 主合同号（作业系统生成后回填）
    private int approvalRound;             // 审批轮次（退回发起人/审核回滚后重发时 +1）
    private String approvalFlowId;         // 当前轮审批流实例号（审批流系统回调时回填）
    private String jobRequestId;           // 当前轮作业请求号（发送/重发作业时由聚合生成）
    private String remark;                 // 退回/回滚备注
    private List<DomainEvent> events;      // 本事务内收集的事件

    // 动作 = 状态机迁移（guard + 迁移 + 事件），不调外部系统
    public void accept(Operator op, RiskCheckResult risk) {...}        // SUBMITTED→ACCEPTED
    public void confirmCreditInfo(Operator op, SupplementaryCreditInfo info) {...} // ACCEPTED 自环
    public void startApproval(Operator op) {...}                      // ACCEPTED→IN_APPROVAL
    public void onApprovalPassed() {...}                              // IN_APPROVAL→APPROVED
    public void onApprovalReturnedToInitiator(String remark) {...}    // IN_APPROVAL→ACCEPTED
    public void onApprovalReturnedToCustomer(String remark) {...}     // IN_APPROVAL→已退回客户(终态)
    public void sendToWorkflow(Operator op) {...}                     // APPROVED→MC_GENERATING
    public void onMasterContractGenerated(String contractNo) {...}    // MC_GENERATING→MC_READY
    public void onMasterContractFailed(String reason) {...}           // MC_GENERATING→MC_FAILED
    public void resendToWorkflow(Operator op) {...}                   // MC_FAILED→MC_GENERATING
    public void bookAndIssue(Operator op) {...}                       // MC_READY→ISSUED(终态)
    public void rollbackToAccept(Operator op, String remark) {...}    // APPROVED/MC_FAILED/MC_READY→ACCEPTED
}
```

- 每条动作的 guard 即状态机迁移表（附录 A），guard 失败抛业务异常（错误码），**不产生状态变化**；
- 风控不通过：受理用例直接报错，聚合不迁状态、无失败状态（业务确认）；
- 详情确认（补充信贷信息）是 ACCEPTED 内的普通动作，不迁状态（业务确认）；
- 聚合不持有：签约要素完整数据、保证金账户完整数据、审批流进度、主合同内容——分别靠引用、防腐层、读模型获取。

### 6.3 值对象

Money（金额+币种）、DateRange、CustomerInfo、Operator（操作员+角色）、SupplementaryCreditInfo、SigningElementRef、MarginAccountRef、Channel。

### 6.4 领域事件与副作用（业务已确认版）

| 事件 | 发出时机 | 副作用（handler） |
|---|---|---|
| LoiApprovalStarted | 发起审批 | **调审批流系统创建流程**（行内自有系统） |
| MasterContractRequested | 发送作业/重发作业 | **调作业系统生成主合同** |
| LoiIssued | 下柜开立成功 | **通知网银/客户——唯一的对外通知**（已确认） |

**不建事件**（业务确认无副作用，纯落库/迁状态）：预申请接收、正式申请提交、背景审核通过、受理完成、补充信贷信息确认、审批通过、退回发起人、退回网银、主合同生成成功。原则：**领域事件只承载需要可靠执行的副作用**，状态迁移本身由状态机 + 审计表承载。

### 6.5 签约公共上下文（general 模块）

- **SigningElement 聚合**：签约要素号、客户基本信息、签约机构、签约主体、关联额度、合同实例号、状态。用例：新增签约要素；对外接口：合同中心查询签约主体/机构（演示防腐层入站）。保函与票据共用（生产现状即共用表结构，本方案明确**所有权归 general**，其他产品只经其应用服务访问）。
- **MarginAccount 聚合**：保证金账号、户名、状态（**已预开 → 已开户 → 已入金**）。分工（业务确认）：**预开由网银签约时执行**，我方仅随正式报文接收账号；**受理时我方调账户中台做实际开户、入金**——这段"开户+入金"逻辑在 general 内实现（领域服务 `MarginAccountDomainService.openAndDeposit`，port 为 `MarginMiddlePlatformPort`），**对外只暴露 general 的应用服务**（`MarginAppService.openAndDeposit(...)`）——保函与票据共用同一份实现，各自上下文只保留自己的编排；跨产品不得直接触碰 general 的领域服务。
- general 以自包含小上下文打包（domain/app/infra/adapter 同模块），生产可独立部署为微服务，产品模块改走 feign（api 模块已有契约定义）；
- **general 准入规则**：只放跨产品稳定的共性能力；渠道差异、产品个性化一律不进 general（保函的渠道差异由保函上下文内的处理器和适配器承接，避免波及票据）；
- **部署与一致性**：DEMO/首期 general 与产品**同库部署**（模块级复用，事务边界不跨服务）；微服务化列为后续演进，届时需补偿策略：保证金预开成功但后续失败→释放保证金账户；签约要素查询失败→受理前置校验失败不落单；预开若调核心系统需幂等+补偿（实施指南细化）。

### 6.6 领域服务

- `MarginAccountService.preOpen`（保证金预开，general 内）；
- 受理前检查中的"基本信息校验"规则作为聚合私有方法（如保函要素完整性），风控检查在应用层外呼。

---

## 7. 应用层用例（接口地图）

### 7.1 用例清单

| # | 环节 | 入口 | REST 接口 | 用例（application） | 聚合动作 | 事件 |
|---|---|---|---|---|---|---|
| 1 | 签约要素维护 | 客户经理页面 | `POST /signing-elements` | CreateSigningElement | 构造 SigningElement | — |
| 2 | 三方预申请 | 外部渠道 L601 | `POST /loi/pre-apply` | StandardPreApplyPipeline（三板斧管道） | 构造/重推 PreApplication | — |
| 3 | 背景审核 | 客户经理按钮 | `POST /loi/pre-applications/{id}/review`（通过/驳回） | ReviewPreApplication | reviewPassed()/rejected() | — |
| 4 | 正式申请 | 网银回调/直连渠道 | `POST /loi-applications` | SubmitLoiApplication | 构造 LoiApplication（SUBMITTED，含网银预开的保证金账号）；报文带 preApplyNo 时同事务将 PreApplication→USED（两聚合）；字段以正式报文为准，有预申请时校验客户身份一致（假设见 §15） | — |
| 5 | 受理 | 客户经理按钮 | `POST /loi-applications/{id}/accept` | AcceptLoiApplication（风控检查 + 基本信息校验 + **调账户中台开户入金**） | accept() | — |
| 6 | 详情确认 | 页签保存按钮 | `PUT /loi-applications/{id}/credit-info` | ConfirmCreditInfo | confirmCreditInfo() | — |
| 7 | 发起审批 | 客户经理按钮 | `POST /loi-applications/{id}/approval` | StartApproval | startApproval() | LoiApprovalStarted |
| 8 | 审批回执 | 审批流系统回调 | `POST /loi-applications/{id}/approval-result`（通过/退回发起人/退回网银） | HandleApprovalCallback | onApprovalPassed()/onApprovalReturnedToInitiator()/onApprovalReturnedToCustomer() | — |
| 9 | 发送作业 | 客户经理按钮 | `POST /loi-applications/{id}/master-contract` | SendToWorkflow | sendToWorkflow() | MasterContractRequested |
| 10 | 重发作业 | 客户经理按钮 | `POST /loi-applications/{id}/master-contract/resend` | ResendToWorkflow | resendToWorkflow() | MasterContractRequested |
| 11 | 审核回滚 | 客户经理按钮 | `POST /loi-applications/{id}/rollback` | RollbackToAccept | rollbackToAccept() | — |
| 12 | 下柜放款 | 客户经理按钮 | `POST /loi-applications/{id}/book-issue` | BookAndIssue | bookAndIssue() | LoiIssued |
| 13 | 主合同状态检查 | 定时任务 | （scheduler 直调用例） | CheckMasterContractJob | onMasterContractGenerated()/onMasterContractFailed() | — |
| 14 | 查询 | 页面 | `GET /loi-applications`、`GET /loi-applications/{id}/detail`、**`GET /loi-applications/{id}/actions`（可用动作查询，前端按钮据此渲染）**、`GET /loi-pre-applications` | 读模型查询服务 | 不走聚合（actions 由状态机迁移表计算） | — |

### 7.2 用例模板（所有用例同构）

```
1. repository.load(id)                     // 取聚合
2. 外呼外部系统（风控/审批流/作业/核心）      // 需要外部结果时
3. aggregate.action(operator, ...)         // 领域规则 + 状态机
4. repository.save(aggregate)
5. eventPublisher.publishAll(aggregate.popEvents())   // outbox，与 3-4 同事务
6. auditLog.record(操作员/动作/对象/备注)             // 审计落表，与上面同事务
```

### 7.3 角色权限

- `@RequireRole(Role.CUSTOMER_MANAGER)` 注解标在用例方法上，AOP 切面类放在 adapter 模块统一拦截（生产可下沉 scfp-common 的切面/拦截器；DEMO 简化：请求头携带 mock 操作员）。回调接口（网银/审批流/渠道）与定时任务不加角色注解，视为系统角色；
- 角色定义集中在 api 模块，前端按钮与接口角色一一对应，杜绝各 controller 各自校验。

### 7.4 全流程编排权（痛点 1 的完整闭环）

- 状态机是**唯一编排事实来源**：什么状态允许什么动作、guard 条件全部收敛在聚合迁移表（附录 A）；
- 前端不承载流程知识：进入详情页先调 `GET /loi-applications/{id}/actions`，后端按当前状态返回可用动作列表（动作/接口/角色），前端只渲染按钮；
- 分支与先后顺序（退回后重新发起、失败后重发/回滚）由状态机 guard 决定，任何一方想新增动作必须改迁移表——产品能力的全集从后端代码可查；
- README 附端到端时序图（两个入口 × 七环节 × 全部分支），"看文档即知全流程"。

---

## 8. L601 三板斧管道

### 8.1 管道总览

```
L601 入口统一接收 L601PreApplyVO
  → 【前置层】adapter 的 L601PreApplyAssembler 组装 PreApplyCommand，保留原始金额
  → 【标准层】ChannelHandlerRegistry 选定处理器，StandardPreApplyPrepareService.prepare 准备上下文
        校验公共字段，命令工厂使用渠道策略解释金额并构建值对象
        查询客户资料和当前渠道关联信息，构建本次 PreApplyContext
        检查客户状态与签约关系，按需处理通用附件
  → 【编排层】ChannelPreApplyHandler.process 按需组合项目、合同和附件服务，补充本次上下文
  → 【标准层】StandardPreApplyProcessService.process 统一校验最终资料、核对下载结果、补充申请要素
  → 【标准层】SavePreApplicationService.save 开启事务
        按 channelCode + channelBizNo 查重，聚合决定首推或重推
        仓储通过 PreApplicationConverter 及 PreApplicationMapper 写库，同事务记录审计
  → 【编排层】保存事务提交后，PreApplyNotifyService.notifyIfRequired 按需分发额外回执，再返回预申请号及状态
```

请求使用顶层公共字段 `channelCode`、`applicationId`、`applicationTime`、`customerNo`、`customerName`、`amount`、`currency`、`startDate`、`endDate`、`guaranteeType` 和 `signingElementNo`。`applicationTime` 使用带时区偏移的 ISO-8601 时间，重推保存本次提交时间。`attachments` 列表项提供 `fileId` 和 `downloadVerificationCode`，渠道增量字段放在 `extensions` 对象中。响应里的 `preApplyNo` 是银行侧生成的预申请号。完整请求见 [演示脚本](../scripts/demo.http)。

首推和重推共用这一顺序。公共字段、金额或期限校验失败会跳过客户查询。客户端口 `CustomerQueryPort.queryCustomer` 同时返回客户基本资料，空结果对应 `CUSTOMER_NOT_FOUND`，查询故障保留原异常。客户存在时再查关联信息。演示环境默认客户存在，客户状态及签约关系只记日志。原申请客户名称和文件引用随聚合保存，临时查询结果及下载标识只在上下文中使用。

通用和专属下载互斥，文件下载、外部资料查询及通知均使用日志或示例数据。常规 HTTP 入口下，保存事务覆盖查重、状态迁移、写库和审计。审计失败回滚且不通知，通知失败不会撤销已提交的申请。

### 8.2 演示渠道差异清单

| 渠道 | 公共字段的语义差异 | 个性化（编排层插件） |
|---|---|---|
| CHANNEL_A | `amount` 以元计价 | 查询项目和合同 |
| CHANNEL_E | `amount` 以元计价 | 无 |
| CHANNEL_B | 同一个 `amount` 字段以分计价 | 查询项目，再用关联客户号补充接入方基本信息 |
| CHANNEL_C | 同 A | `process` 校验 `extensions.tradeMode`，查询合同并处理专属下载 |
| CHANNEL_D | 同一个 `amount` 字段以万元计价 | 无 |
| EBANK（网银） | **不走 L601**。网银是"正式申请"入口（用例 4）而非预申请渠道，分两种形态：三方客户走网银签约（报文带 preApplyNo，预申请随之变已使用）/ 网银版直客（不带 preApplyNo） | — |

新增渠道在应用层注册 `ChannelPreApplyHandler`，按需注入公共服务。需要外呼时由应用层定义端口，基础设施适配器实现协议转换。需要额外回执时，再实现 `PreApplyNotifyAction`。当前仅 B、C 注册了通知动作，A、D、E 跳过额外通知，保留标准接口响应。项目、合同、业务金额核对和要素补充均为日志占位。

### 8.3 关键接口定义

```java
/** 全渠道共用的业务处理器契约。 */
public interface ChannelPreApplyHandler {
    /** 登记接入方编码。 */
    String channelCode();

    /** 默认以主货币单位提交金额。 */
    default BigDecimal interpretAmount(BigDecimal amount) { return amount; }

    /** 专属下载替代通用下载。 */
    default boolean usesCustomDownload() { return false; }

    /** 接收公共处理结果，按需补充渠道资料。 */
    default void process(PreApplyContext context) {}
}
```

详见 [从 Controller 开始阅读 L601](l601-pre-apply-ddd.md)。

---

## 9. 外部系统防腐层

每个外部系统在 domain 定义 port 接口，infrastructure 提供 mock 实现；入站数据在 adapter 边界翻译成领域模型，**领域模型永不直接使用外部报文对象**。

| 系统 | 方向 | port 接口（domain） | mock 行为（infrastructure） |
|---|---|---|---|
| 风控 | 出 | `RiskSystem.check(...)`、`RiskSystem.queryResult(...)`（详情页风控结果页签） | mock：可配置通过/不通过（演示受理报错分支）；存储检查结果供 queryResult 查询 |
| 账户中台（保证金） | 出 | `MarginMiddlePlatformPort.openAccount(...)`、`deposit(...)`（受理时开户/入金，定义在 general） | mock：可配置成功/失败（演示受理报错分支与幂等补偿要点） |
| 审批流（自有） | 出/入 | `ApprovalSystem.startFlow(...)`、`ApprovalSystem.queryFlow(...)`（详情页审批信息查询）；入站走用例 8 回调接口 | mock：创建流程后按配置延迟自动走完四岗并回调；支持退回发起人/退回网银配置；queryFlow 返回四岗节点进度与各岗审核意见（详情页审批流节点图/审核意见页签） |
| 作业 | 出 | `JobSystem.submit(...)`、`JobSystem.queryStatus(...)` | mock：按配置延迟置成功/失败（演示 MC_FAILED→重发） |
| 核心 | 出 | `CoreSystem.bookAndIssue(...)` | mock：成功（可配置失败演示审核回滚入口） |
| 网银 | 入/出 | 入站走用例 4；`EbankNotifier.notify(...)` | 通知 mock：记录日志（outbox 重试可观察） |
| 合同中心 | 入 | `GET /signing-elements/{id}/parties`（general 提供） | 演示入站防腐：合同中心查询签约主体/机构 |

---

## 10. 领域事件机制（outbox）

```
聚合动作收集事件 → repository.save 后同一事务内 eventPublisher.publishAll()
  → 事件落表 t_domain_event_outbox（status=NEW）
  → OutboxDispatcher（@Scheduled 5s）：取 NEW → 按事件类型路由到 handler 列表 → 成功置 SUCCESS
  → 失败：retry_count+1、next_retry_time 指数退避；超过 5 次置 DEAD（人工介入）
```

- handler 注册：`DomainEventHandler<T>` 按事件类型自动注册（Spring 收集），**handler 必须幂等**；
- **幂等设计（关键）**：outbox 行 ID 是"投递去重键"（同一条事件重投不重复执行）；下游幂等键用**轮次标识**——同一笔申请会合法地产生多次发起审批（退回发起人重发/审核回滚后重发）与多次发送作业（失败重发），因此 `LoiApprovalStarted` / `MasterContractRequested` 事件体携带 `approvalRound` / `jobRequestId`；handler 执行前加载聚合检查"本轮是否已有 approvalFlowId / jobRequestId"，有则跳过，无则调用外部系统并以该标识作为下游幂等键；
- 生产替换：OutboxDispatcher 投递改为发 MQ，handler 结构不变——接口边界即替换点；
- 表结构：`t_domain_event_outbox(id, event_type, payload, status, retry_count, next_retry_time, created_time, last_error)`。

---

## 11. 定时任务

- `CheckMasterContractJob`（演示周期 30s）：查状态为 MC_GENERATING 的申请 → 逐笔调用例 `CheckMasterContract`（复用 7.1 用例模板：load → JobSystem.queryStatus → aggregate.onMasterContractGenerated()/onFailed() → save → publish）;
- **定时任务只触发用例，不直接改状态**——能否迁移、迁到哪由聚合决定（解决痛点 5）。

---

## 12. 读模型

- 详情页页签（业务确认）：**基本信息、关联额度、关联担保信息、风控结果、流水信息、补充信贷信息、审批流节点图、审核意见信息**（"等"预留扩展）。对应 `LoiDetailVO` 各区块：
  - 基本信息：聚合字段直查；
  - 关联额度：签约要素的关联额度（general 查询）；
  - 关联担保信息：DEMO 假设取签约要素/补充信贷信息中的担保要素（真实来源实施时确认）；
  - 风控结果：经 `RiskSystem.queryResult` 查（mock 存储受理时的检查结果）；
  - 流水信息：申请侧操作流水（审计表 `t_operation_log`）+ 保证金预开等交易流水（mock，真实来源实施时确认）；
  - 补充信贷信息：聚合值对象；
  - 审批流节点图 + 审核意见信息：经 `ApprovalSystem.queryFlow` 查四岗节点进度与各岗意见；
- 查询服务接口 `LoiQueryService` 定义在 application，实现在 infrastructure（mapper 仅存在于 infrastructure），表 join / 并行查询 + 外部系统查询，**不加载聚合**；
- 列表查询（开立管理页）同理走查询服务，聚合只服务于命令路径。

---

## 13. 数据表设计（H2，演示用）

| 表 | 说明 | 要点 |
|---|---|---|
| `t_pre_application` | 三方预申请 | channel_code+channel_biz_no 唯一索引（幂等键）；status；signing_element_no |
| `t_loi_application` | 开立申请 | status；值对象列平铺（金额/币种/起止日/客户字段）；credit_info 列或子表；margin_account_no；pre_apply_no；master_contract_no；remark |
| `t_signing_element` | 签约要素（general） | 客户/机构/主体/额度/合同实例号 |
| `t_margin_account` | 保证金账户（general） | 账号/户名/状态 |
| `t_domain_event_outbox` | 事件发件箱 | 见第 10 节 |
| `t_operation_log` | 操作审计（简版） | 操作员/动作/对象编号/时间/备注，用例模板第 6 步写入；支撑详情页流水信息页签 |

生产落地时表结构与存量表差异通过 infrastructure 映射层隔离，不要求先行改表（见实施指南）。

---

## 14. DEMO 交付物

### 14.1 目录结构

```
scfploi-ddd-demo/
├── pom.xml                        # 父 POM：Java 8、Spring Boot 2.7.x
├── README.md                      # 给领导：架构讲解 + 演示指引
├── docs/implementation-guide.md   # 给同事：生产落地做法
├── scfploi-demo-boot/             # 启动类、配置、H2 初始化、mock 数据
├── scfploi-demo-adapter/          # controller / esb(L601) / scheduler / 角色AOP
├── scfploi-demo-api/              # 入站报文 DTO、REST DTO、feign 契约、错误码
├── scfploi-demo-application/      # 用例、事件处理器、L601 管道与扩展点
├── scfploi-demo-domain/           # 聚合、值对象、状态机、事件、port 接口
├── scfploi-demo-infrastructure/   # MyBatis-Plus 实现、ACL mock、渠道适配器、outbox
├── scfploi-demo-general/          # 签约要素 + 保证金账户（自包含小上下文）
└── scfpbill-demo/                 # 票据 stub：调用 general 的保证金开立，演示共性复用
```

### 14.2 README.md 章节（给领导）

1. 现状三痛点（一张图：if-else 散列 / 入口散落 / 重复开发）；
2. 目标架构总览图（上下文图 + 模块图 + 分层职责）；
3. 三板斧管道图（L601 改造前后对比）；
4. 保函开立状态机图（全流程一张图，含失败/退回/回滚分支）；
5. 关键机制（outbox 可靠投递、防腐层、定时任务改用例、读模型、权限集中）；
6. 演示路径与预期收益（每条痛点 → 对应机制 → 收益）。

### 14.3 实施指南章节（给同事，随 DEMO 编写）

1. 每个模块/机制在生产落地的对照写法（含与现有框架启动类/配置类的接法）；
2. 迁移策略：新交易走新链路 → 旧接口逐步切流 → 存量数据映射层兼容 → 状态机上线期以存量状态值为准做双向校验；
3. 定时任务改造步骤；outbox 换 MQ 的替换点；审批流四岗回执的幂等处理；
4. 共享上下文落地：general 先以模块形式共用，再独立部署微服务，产品侧改 feign；票据存量签约要素 CRUD 按"双写→切流→下线"迁移到 general 应用服务；
5. 注意事项：聚合并发更新（乐观锁版本号）、大事务拆解、事件 handler 幂等清单。

### 14.4 演示剧本（README 内嵌 + scripts/demo.http）

主链路：维护签约要素 → 渠道 A 推预申请 → 渠道 B（同字段、金额单位不同）推预申请 → 渠道 C（专属下载）推预申请 → 背景审核通过（已确认）→ 网银发起正式申请（带 preApplyNo + 网银预开的保证金账号，预申请变已使用）→ 受理（风控 + 账户中台开户入金）→ 确认补充信贷信息 → 发起审批（mock 四岗自动通过）→ 发送作业 → 定时任务查到成功 → 下柜放款 → 已开立（outbox 通知网银）。
分支演示：网银版直客（不带 preApplyNo 直接正式申请）→ 渠道重推（已确认报错 / 已退回可重推）→ 风控不通过受理报错 → 审批退回发起人改后重发（第二轮审批，轮次+1）→ 退回网银终态 → 作业失败→重发（同轮幂等演示）→ 审核回滚。

---

## 15. 遗留假设与实现者决定

**已标注假设（DEMO 按此实现，业务方可在评审时纠正）**：

1. 渠道重推仅允许从已退回发起（PENDING_CONFIRM 重推视为重复推送报错）；
2. 正式申请字段以网银/直连报文为准，有预申请引用时校验客户身份一致（不一致报错）；
3. 详情页"关联担保信息""流水信息"的数据来源为演示假设（担保取签约要素/补充信贷信息，流水取审计表+mock 流水），实施时按真实来源替换；
4. 重复发起审批/发送作业的幂等按"轮次标识"设计（见第 10 节）；真实审批流/作业系统若不支持幂等键，实施指南给出替代做法；
5. 受理时保证金开户/入金调账户中台，幂等键为"保证金账号+申请号"，失败补偿要点见实施指南。

**业务确认决议（2026-12-05，已写入正文）**：

1. 合同传影像由网银侧执行，我方无归档动作（见 §2.2 非目标）；
2. 保证金预开由网银签约时执行，我方**受理时**调账户中台做实际开户、入金（见 §6.5、§9，共享逻辑挂载点移至受理用例）；
3. 客户经理待办通知不需要——预申请接收/正式申请提交不建事件（见 §6.4）；
4. 退回网银不通知网银/客户——不建事件（见 §6.4）。

**留给实现者的决定**（不影响方案走向，实现时定）：

- 错误码规范与枚举英文命名；包名（拟 `com.scf.ploi.demo.*`）；
- Lombok 使用（采用，生产同栈惯例）；
- mock 系统延迟/成功失败配置方式（拟 application.yml + 内存配置接口）；
- H2 初始化数据与演示脚本细节；
- 审批流 mock 的退回操作触发方式（拟配置注入"下一岗动作"枚举）；
- 包名 `com.scf.ploi.*` 为 DEMO 占位，生产包名未提供，落地时全局替换。

**已知风险**：生产表结构与 DEMO 表差异大 → 落地时 infrastructure 映射层隔离，不要求先行改表；生产存量状态值与新状态机映射需双轨校验（实施指南细化）。

---

## 附录 A　状态机完整迁移表

### A.1 PreApplication

| 当前状态 | 动作 | 触发者 | guard | 目标状态 | 事件 |
|---|---|---|---|---|---|
| （新） | 渠道推送 | 三方渠道(L601) | 幂等通过（无同渠道流水号记录） | PENDING_CONFIRM | PreApplicationReceived |
| PENDING_CONFIRM | 背景审核通过 | 客户经理 | — | CONFIRMED | — |
| PENDING_CONFIRM | 背景审核驳回 | 客户经理 | — | RETURNED | — |
| RETURNED | 渠道重新推送 | 三方渠道(L601) | — | PENDING_CONFIRM | PreApplicationReceived |
| CONFIRMED | 渠道重新推送 | 三方渠道(L601) | ✗ **直接报错** | — | — |
| CONFIRMED | 正式申请到达 | 网银/直连渠道 | — | USED（终态） | — |

### A.2 LoiApplication

| 当前状态 | 动作 | 触发者 | guard | 目标状态 | 事件 |
|---|---|---|---|---|---|
| （新） | 正式申请提交 | 网银回调/直连渠道 | 关联预申请时其状态为已确认；保证金账号随报文传入（网银预开） | SUBMITTED | — |
| SUBMITTED | 受理 | 客户经理 | **风控通过且保证金开户入金成功**（外呼失败→报错，状态不动） | ACCEPTED | — |
| ACCEPTED | 确认详情 | 客户经理 | — | ACCEPTED（自环） | — |
| ACCEPTED | 发起审批 | 客户经理 | 补充信贷信息已确认 | IN_APPROVAL | LoiApprovalStarted |
| IN_APPROVAL | 审批通过（回执） | 审批流系统 | — | APPROVED | — |
| IN_APPROVAL | 退回发起人（回执） | 审批流系统 | — | ACCEPTED | — |
| IN_APPROVAL | 退回网银（回执） | 审批流系统 | — | RETURNED_TO_CUSTOMER（终态） | LoiApprovalReturnedToCustomer |
| APPROVED | 发送作业 | 客户经理 | — | MC_GENERATING | MasterContractRequested |
| MC_GENERATING | 定时查到成功 | 定时任务(用例) | — | MC_READY | MasterContractGenerated |
| MC_GENERATING | 定时查到失败 | 定时任务(用例) | — | MC_FAILED | — |
| MC_FAILED | 重发作业 | 客户经理 | — | MC_GENERATING | MasterContractRequested |
| MC_READY | 下柜放款 | 客户经理 | — | ISSUED（终态） | LoiIssued |
| APPROVED | 审核回滚 | 客户经理 | — | ACCEPTED | — |
| MC_FAILED | 审核回滚 | 客户经理 | — | ACCEPTED | — |
| MC_READY | 审核回滚（下柜失败后） | 客户经理 | — | ACCEPTED | — |

审核回滚后链路：改补充信贷信息 → 重新发起审批 → 审批通过 → 重新生成主合同 → 重新下柜。

## 附录 B　用例-事件-副作用汇总表

| 用例 | 事件 | handler | 可靠性 |
|---|---|---|---|
| StartApproval | LoiApprovalStarted | 调审批流系统创建流程 | outbox（投递去重=outbox行ID；下游幂等=approvalRound） |
| SendToWorkflow / ResendToWorkflow | MasterContractRequested | 调作业系统生成主合同 | outbox（投递去重=outbox行ID；下游幂等=jobRequestId） |
| BookAndIssue | LoiIssued | 通知网银/客户 | outbox（唯一对外通知） |
