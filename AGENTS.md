# AGENTS.md

本文件面向 AI 编程助手，说明项目结构、关键约定与常见坑，便于快速、准确地理解与改动本项目。

## 项目概述

保函产品（scfploi）基于 DDD 思想重构的**可运行主干 DEMO**，跑通"签约要素维护 → 三方预申请 → 网银正式申请 → 受理 → 审批 → 主合同生成 → 下柜开立"全流程，含失败/退回/回滚分支。

- 完整设计见 [docs/2026-12-05-scfploi-ddd-demo-design.md](docs/2026-12-05-scfploi-ddd-demo-design.md)
- 生产落地做法（坑、迁移顺序）见 [docs/implementation-guide.md](docs/implementation-guide.md)

## DEMO 实现约定

- 优先展示 DDD 分层、职责和业务步骤的调用顺序。除非用户明确要求具体实现，新增业务细节和外部系统交互默认用有业务含义的方法记录中文日志占位，避免为演示额外维护模拟数据、配置或外部依赖。
- 注释和日志要明确标注演示占位及默认结果，避免打印客户信息、文件校验码等敏感内容。保留可运行主流程和已有的核心校验、状态迁移、失败分支。

## 技术栈

- Java 8 字节码（`maven.compiler.release=8`），构建环境 JDK 17 + Maven 3.9
- Spring Boot 2.7.18
- MyBatis-Plus 3.5.7
- Lombok 1.18.30
- H2 2.1.214（内存库，零外部依赖）

## 模块结构（依赖方向是评审红线）

```
scfploi-ddd-demo/           聚合工程（packaging=pom）
├── scfploi-demo-boot/          启动类、配置、H2 表结构、端到端集成测试
├── scfploi-demo-adapter/       REST 入口 / L601 esb / 定时任务 / 角色 AOP
├── scfploi-demo-api/           契约：报文 DTO / 角色 / 统一响应
├── scfploi-demo-application/   用例编排、事件处理器、三板斧管道、扩展点、读模型接口
├── scfploi-demo-domain/        聚合、状态机、值对象、领域事件、端口（零依赖）
├── scfploi-demo-infrastructure/ MyBatis-Plus、防腐层 mock、outbox、渠道适配器、查询实现
├── scfploi-demo-general/       签约要素 + 保证金账户（共享上下文）
├── scfpbill-demo/              票据 stub（复用 general 演示）
├── scripts/demo.http           演示脚本
└── docs/                       设计文档 + 实施指南
```

依赖方向（不可反向）：

- `domain` 零依赖
- `application → domain / api / general`
- `infrastructure → domain / application / general`（实现 application 定义的端口接口，既定折中）
- `adapter → application / api`
- **任何模块不得反向依赖 boot**

分层职责一句话：adapter 只做报文与角色；application 只做编排与外呼；domain 只做规则与状态；infrastructure 只做 IO。

对象转换命名约定：adapter 使用 `Assembler` 组装接口报文与应用命令，infrastructure 使用 `Converter` 转换领域对象与持久化对象，`Mapper` 专用于 MyBatis 数据访问接口。

## 核心机制（改动前必读）

- **两个聚合、两张状态机**：`PreApplication`（三方预申请）与 `LoiApplication`（开立申请主状态机）。状态机是编排的**唯一事实来源**，动作 = guard + 迁移 + 事件，迁移表静态可查。
- **新增动作必须改迁移表**：`LoiApplicationDO.allowedActions` + 对应动作方法。
- **领域事件仅 3 个**：`LoiApprovalStarted`、`MasterContractRequested`、`LoiIssued`。事件与业务同一事务落 outbox，后台可靠投递、指数退避、死信告警。
- **三板斧管道**（L601 统一预申请）：`L601PreApplyAssembler` 组装 `PreApplyCommand`。在 `application.preapply` 中，`ChannelHandlerRegistry` 只路由一次。`StandardPreApplyPrepareService.prepare` 统一校验、标准化、查询客户和关联信息、处理通用附件。每笔申请独享的 `PreApplyContext` 依次交给 `ChannelPreApplyHandler.process`、`StandardPreApplyProcessService.process` 和 `SavePreApplicationService.save`。保存事务包含查重、状态迁移、写库和审计。提交后由 `PreApplyNotifyService.notifyIfRequired` 按已保存聚合的渠道编码查找可选通知动作。
- **新增接入方**：在应用层注册 `ChannelPreApplyHandler`，按需组合项目、合同、附件等服务。所有渠道必经的步骤放在标准预处理或渠道补充后的标准业务服务。外部调用通过端口交给基础设施 Adapter，避免传递整个上下文。专属下载通过 `usesCustomDownload` 替代通用下载，仅需额外回执的渠道注册 `PreApplyNotifyAction`，其他渠道直接返回标准响应，无需空实现。
- **共享上下文 general**：只放跨产品稳定共性，渠道差异/产品个性化一律不进 general。
- **防腐层**：每个外部系统一个 port + 独立 DTO，边界处翻译成领域模型。
- **定时任务只触发用例**，迁移由聚合决定；读模型查询服务直查，不加载聚合。
- **角色集中声明**：`@RequireRole` 标在用例入口，AOP 统一拦截（fail-closed）。

## 代码注释（强制）

- 项目所有模块中，新增或修改的业务代码、基础设施代码和测试代码都必须配有中文注释。修改已有逻辑时，补齐缺失的注释并同步更新受影响的注释。
- 类、接口、构造方法和方法使用 Javadoc 说明职责。具有业务含义的字段和常量，以及流程阶段、分支、状态迁移、异常转换和事务边界，在对应代码处说明其用途和约束。
- 测试注释要说明验证的业务场景和预期结果。注释应解释规则、原因或执行顺序，避免逐行复述代码。交付前检查本次变更中的注释是否齐全、准确。

## 常用命令

```bash
mvn test                                        # 全量测试（含端到端集成测试）
mvn -pl scfploi-demo-boot -am install -DskipTests
mvn -f scfploi-demo-boot/pom.xml spring-boot:run # 启动（H2 内存库）

# 演示：按 scripts/demo.http 请求序列逐个发送
# 分支开关在 scfploi-demo-boot/src/main/resources/application.yml 的 demo.*：
#   demo.risk.pass=false / demo.approval.auto-return=toInitiator|toCustomer
#   demo.job.result=fail / demo.margin.fail=true
```

## ⚠️ 已知坑（改动时务必注意）

1. **MyBatis-Plus `updateById` 默认跳过 null 字段**：聚合"置空"语义（清 flowId、清 reviewReason）会不落库。置空场景要么更新分支全列显式 `UpdateWrapper.set`，要么确认 update-strategy 配置。
2. **mapper 扫描**：`@MapperScan` 只扫启动类所在包，多模块工程必须在启动类显式列 mapper 包名。
3. **PO 必须有 `@TableId`**：业务号做主键用 `@TableId(type = IdType.INPUT)`，否则 MP 不注入 `selectById` 等内置方法。
4. **H2 写 TIMESTAMP 向秒取整**：outbox 退避等时间比较场景，保留"到期时间置过去 1ms"的写法。
5. **mock 审批流同步完成会与 handler 回填 flowId 重入冲突**：写集成测试用短延迟 + 轮询，不要 0ms 同步。
6. **集成测试必须 `*Test` 命名**：Surefire 默认 include 规则不匹配 `*IT`，`mvn test` 会静默跳过（曾导致端到端测试从未被执行）。要么命名 `*Test`，要么配 failsafe。
7. **outbox 投递先条件更新认领（NEW→PROCESSING）再执行 handler**：handler 幂等是"检查后执行"，认领前的并发窗口（调度线程 + 手动 dispatchOnce / 多实例）必须靠条件更新关闭。
8. **审批回执必须防过期**：同一申请会合法产生多轮审批，回执需回显 `approvalRound`（DTO 已带），用例按轮次/flowId 拒绝迟到回执；结果已应用时幂等成功，避免回调重试风暴。

## 文档指引

- 想改/加业务规则 → 先读 domain 包与状态机迁移表
- 想改/加渠道接入 → 先读 application.preapply 内的管道与渠道处理器，外部调用再看 infrastructure 的适配器
- 想改/加外部系统对接 → 先读 infrastructure 防腐层与 application 端口
- 想落到生产 → 先读 [docs/implementation-guide.md](docs/implementation-guide.md)
