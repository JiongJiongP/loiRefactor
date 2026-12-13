# 保函产品 DDD 重构 —— 主干 DEMO

基于 DDD 思想对保函产品（scfploi）重构的**可运行主干 DEMO**：完整跑通"签约要素维护 → 三方预申请 → 网银正式申请 → 受理 → 审批 → 主合同生成 → 下柜开立"全流程，含失败/退回/回滚分支。设计依据见 `docs/2026-12-05-scfploi-ddd-demo-design.md`，生产落地做法见 `docs/implementation-guide.md`。

---

## 一、现状痛点

| # | 痛点 | 表现 |
|---|---|---|
| 1 | 业务总体把控缺失 | 入口散落在 adapter 各 controller，只有熟悉的人知道产品全流程做什么、状态怎么流转 |
| 2 | L601 大量 if-else | 同一交易内散列各接入方差异，一方变化就改共享类，影响其他产品 |
| 3 | 跨产品共性重复开发 | 保证金开立保函/票据各一套；签约要素共用表结构但增删改查各自实现 |

## 二、目标架构总览

```
┌────────────────── 保函开立上下文 (scfploi-demo-*) ──────────────────┐
│  adapter     controller（前端入口）/ esb（L601 入站）/ scheduler      │
│  api         对外契约：报文 DTO / 角色声明 / 统一响应                   │
│  application 用例编排（一用例一方法）+ 领域事件处理器 + L601 管道        │
│  domain      聚合（LoiApplicationDO/PreApplicationDO）+ 状态机         │
│              值对象 + 领域事件 + 仓库/外部系统端口（零依赖）             │
│  infrastructure  MyBatis-Plus 持久化 + 外部系统防腐层(mock) + outbox   │
└───────────────┬───────────────────────────────────┬──────────────────┘
                │ 引用（只存编号）                     │ 防腐层
     ┌──────────▼──────────┐           ┌─────────────▼────────────────┐
     │ 签约公共上下文        │           │ 审批流(自有)/作业/核心/风控/    │
     │ (general 模块)       │           │ 账户中台/网银 —— 全部 mock      │
     │ 签约要素 + 保证金账户 │           └──────────────────────────────┘
     └──────────▲──────────┘
     ┌──────────┴──────────┐
     │ 票据上下文           │  scfpbill-demo stub：复用 general 同一份
     └─────────────────────┘  保证金逻辑（痛点 3 的解法实证）
```

**分层职责一句话**：adapter 只做报文与角色；application 只做编排与外呼；domain 只做规则与状态；infrastructure 只做 IO。

**两个聚合，两张状态机**（预申请与开立申请是两条记录，前者被后者"使用"）：

```
三方预申请 PreApplication（L601 渠道推送）
[待确认] ──背景审核通过──> [已确认] ──正式申请到达──> [已使用] ✓
    │
    │ 背景审核驳回
    ▼
[已退回] ──渠道重新推送──> (回到待确认)        已确认/已使用不允许重推（直接报错）

开立申请 LoiApplication（主状态机，产品全流程的唯一编排事实来源）
[已提交至银行] ──受理──> [已受理] ──发起审批──> [审批中]
   ▲                       │  ▲                 │
   └──审核回滚──────────────┘  └──退回发起人──────┤
                            ├──审批通过──> [已审批] ──发送作业──> [主合同生成中]
                            └──退回网银──> [已退回客户] ✓（终态，客户只能新发一笔）
                                                            │
                    [主合同生成失败] ◄──定时查到失败── [主合同生成中]
                           │ 重发作业                     │ 定时查到成功
                           └─────────────> [主合同生成中] ──> [待下柜开立] ──下柜放款──> [已开立] ✓
审核回滚：已审批 / 主合同生成失败 / 待下柜开立（下柜失败后）→ 已受理，改信贷信息重新走 审批→作业→下柜
```

**状态机是编排的唯一事实来源**：`GET /loi-applications/{id}/actions` 按当前状态返回可用动作（含接口路径与角色），前端只渲染按钮——"什么状态能做什么、下一步去哪"全部收敛在后端，任何人打开 domain 包即读懂产品全流程。

## 三、三板斧管道（L601 渠道 if-else 的解法）

从 [LoiPreApplicationController.preApply 读懂 L601 的 DDD 重构](docs/l601-pre-apply-ddd.md)，跟随一笔渠道 B 的申请了解命令转换、渠道扩展、聚合状态迁移与结果通知。

```
L601 入口接收所有渠道共用的 L601PreApplyVO
  →【前置层】L601PreApplyAssembler 按原始单位组装 PreApplyCommand
  →【标准层】ChannelHandlerRegistry 选定处理器，StandardPreApplyPrepareService 准备公共上下文
  →【编排层】ChannelPreApplyHandler.process 按需组合项目、合同与附件服务
        B 通过端口补充接入方资料，C 校验交易方式并使用专属下载
  →【标准层】StandardPreApplyProcessService 统一核对补充资料、业务金额和附件，补齐申请要素
  →【标准层】SavePreApplicationService.save 在事务中完成查重、首推或重推、保存及审计
  →【编排层】保存事务提交后按需通知（仅 B、C 注册），所有渠道返回预申请号和状态
```

项目查询由 A、B 复用，合同查询由 A、C 复用。客户查询、外呼、下载、项目和合同查询、业务金额核对、要素补充及通知使用日志或示例数据演示。运行演示脚本无需接入外部服务。

## 四、关键机制

| 机制 | 做法 | 解决什么 |
|---|---|---|
| 充血聚合 + 手写状态机 | 动作=guard+迁移+事件，迁移表静态可查 | 痛点 1：全流程可读、不可越界 |
| 三板斧管道 | 前置层/标准层/编排层 | 痛点 2：渠道差异隔离、主流程稳定 |
| 共享上下文 | 签约要素/保证金归 general 所有，产品只经其应用服务访问 | 痛点 3：共性一份实现 |
| 领域事件 outbox | 事件与业务同事务落表，后台可靠投递、指数退避重试、死信 | 副作用（调审批流/作业/通知网银）失败不丢、可重试 |
| 事件最小化 | 只建 3 个事件（发起审批/发送作业/开立通知），无副作用不建事件 | 事件表干净、语义清晰 |
| 防腐层 | 每个外部系统一个 port + 独立 DTO，边界处翻译成领域模型 | 外部变化不侵入领域 |
| 定时任务改用例 | 定时任务只触发用例，迁移由聚合决定 | 不再"定时任务直接改状态" |
| 读模型 | 详情页 8 页签走查询服务直查，不加载聚合 | 查询不撑胖聚合 |
| 可用动作接口 | actions 由状态机迁移表计算 | 编排知识收敛后端 |
| 角色集中声明 | @RequireRole 标在用例入口，AOP 统一拦截（fail-closed） | 杜绝各 controller 各自校验 |

**领域事件仅 3 个**（业务确认）：`LoiApprovalStarted`（调审批流）、`MasterContractRequested`（调作业）、`LoiIssued`（通知网银/客户——唯一的对外通知）。幂等设计：outbox 行 ID 负责投递去重；下游幂等键为**轮次标识**（approvalRound / jobRequestId）——同一笔申请可合法地多轮审批、多次发送作业。

## 五、演示路径与预期收益

| 痛点 | DEMO 演示 | 预期收益 |
|---|---|---|
| 1 把控缺失 | 打开 `LoiApplicationDO` 看动作即知全流程；`/actions` 接口驱动前端按钮 | 新人半天读懂产品，越界操作被 guard 挡下 |
| 2 if-else 散列 | A/B/C 共用报文，演示同字段的单位差异和增量字段 | 渠道处理器组合公共服务，适配器实现外部调用 |
| 3 共性重复 | 票据 stub 与保函共用 general 的保证金"开户+入金" | 共性一处维护、一处测试 |
| — 可靠副作用 | outbox 重试演示（handler 失败自动退避） | 通知/外呼不丢不重 |
| — 失败可控 | 风控不通过/作业失败/审批退回/审核回滚均有显式状态与路径 | 长流程每个失败点都有归宿 |

## 六、如何运行

```bash
# 环境：JDK 17（编译 Java 8 字节码）+ Maven 3.9
mvn test                                   # 全量测试（含端到端集成测试）
mvn -pl scfploi-demo-boot -am install -DskipTests
mvn -f scfploi-demo-boot/pom.xml spring-boot:run   # 启动（H2 内存库，零外部依赖）

# 演示：按 scripts/demo.http 的请求序列逐个发送（IDEA HTTP Client / Postman / curl）
# 分支演示开关在 scfploi-demo-boot/src/main/resources/application.yml 的 demo.* 配置：
#   demo.risk.pass=false           → 受理报错（风控不通过）
#   demo.approval.auto-return=toInitiator / toCustomer → 审批退回分支
#   demo.job.result=fail           → 主合同生成失败 → 重发作业
#   demo.margin.fail=true          → 账户中台入金失败
```

## 七、目录结构

```
scfploi-ddd-demo/
├── scfploi-demo-boot/          启动类、配置、H2 表结构、端到端集成测试
├── scfploi-demo-adapter/       REST 入口 / L601 esb / 定时任务 / 角色 AOP
├── scfploi-demo-api/           契约：报文 DTO / 角色 / 统一响应
├── scfploi-demo-application/   用例、事件处理器、三板斧管道、扩展点、读模型接口
├── scfploi-demo-domain/        聚合、状态机、值对象、领域事件、端口（零依赖）
├── scfploi-demo-infrastructure/ MyBatis-Plus、防腐层 mock、outbox、渠道适配器、查询实现
├── scfploi-demo-general/       签约要素 + 保证金账户（共享上下文）
├── scfpbill-demo/              票据 stub（复用 general 演示）
├── scripts/demo.http           演示脚本
└── docs/                       设计文档 + 实施指南（生产落地必读）
```
