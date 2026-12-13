# 实施指南 —— DEMO 到生产的落地做法

读者：同事。目标：把这套 DEMO 的每个机制搬到真实 scfploi 工程（Java 8 / Spring Boot 2.x / MyBatis(-Plus)）。DEMO 是"形状即答案"，本指南补"怎么接真实系统、怎么切流、有哪些坑"。

## 0. 总原则

1. **新交易走新链路，存量逐步切流**——不搞大爆炸重写；
2. **领域规则只进聚合，外部只进防腐层**——review 时看到 service 里堆 if-else 即打回；
3. **状态机是唯一编排事实来源**——新增动作必须改迁移表（`LoiApplicationDO.allowedActions` + 对应动作方法）；
4. **领域事件只承载需要可靠执行的副作用**，无副作用不建事件（状态迁移由状态机 + 审计表承载）。

## 1. 模块与包的对照

| DEMO | 生产 scfploi | 落地动作 |
|---|---|---|
| scfploi-demo-domain | scfploi-domain | 聚合按 `XxxDO` 命名（对应你们 DO 习惯）；值对象语义命名（**不要叫 XxxVO**，VO 在你们项目是视图对象）；BusinessException 接行内错误码规范 |
| scfploi-demo-application | scfploi-application | 一用例一方法；`@RequireRole` 注解保留在用例入口 |
| scfploi-demo-adapter | scfploi-adapter | controller/esb/scheduler 原样搬；角色 AOP 切面下沉到 **scfp-common**（你们现状切面/拦截器就在 common） |
| scfploi-demo-infrastructure | scfploi-infrastructure | PO/Mapper/防腐层实现；读模型实现 |
| scfploi-demo-api | scfploi-api | 报文 DTO、feign 契约（DEMO 未引入 feign，生产按你们现有 feign 配置加） |
| scfploi-demo-general | scfp-general | **首期以模块级依赖共用**（同库部署，事务不跨服务）；成熟后独立部署微服务，产品侧改走 feign |
| scfpbill-demo | scfpbill | 票据存量签约要素 CRUD 按"双写→切流→下线"迁移到 general 应用服务 |

**依赖方向（评审红线）**：domain 零依赖；application→domain/api/general；infrastructure→domain/application/general（实现 application 定义的适配器/投递器/查询服务接口，这是既定折中）；adapter→application/api。任何模块不得反向依赖 boot。

## 2. 状态机上线

- 上线期**以存量状态值为准做双轨校验**：写一个对照脚本，把存量申请的状态映射到新状态机，发现映射缺口（如某些存量中间态）先补齐迁移表再切流；
- 存量"审批中"数据：四岗进度在审批流系统，新状态机只管三态，回执接口按 `ApprovalCallbackRequestDTO` 三值对接（你们审批流系统回调改造成本低）；
- 聚合并发更新：DEMO 单线程未做乐观锁；生产给 `t_loi_application` 加 `version` 列 + MP `@Version`，save 冲突时报"请刷新后重试"。

## 3. 外部系统对接（mock → 真实）

| 系统 | DEMO port | 生产对接要点 |
|---|---|---|
| 风控 | RiskSystemPort.check/queryResult | check 失败只报错不迁状态（业务确认），报文映射放防腐层 |
| 审批流（自有） | ApprovalSystemPort.startFlow/queryFlow | startFlow 幂等键 = applyNo + round（若行内审批流不支持幂等键：调用前查聚合"本轮是否已有 approvalFlowId"，有则跳过——与 DEMO handler 同逻辑）；四岗回执走 REST 回调 `POST /loi-applications/{id}/approval-result` |
| 作业 | JobSystemPort.submit/queryStatus | 幂等键 = jobRequestId；定时任务保留轮询（若作业支持回调，回调也走同一用例，定时任务降级为兜底） |
| 核心 | CoreSystemPort.bookAndIssue | 下柜失败报错不迁状态 → 客户经理走审核回滚 |
| 账户中台 | MarginMiddlePlatformPort（general 内） | **开户/入金幂等键 = 保证金账号 + 申请号**；入金失败需补偿：已开户未入金的账户按行内规则销户/挂起 |
| 网银 | EbankNotifierPort | 通知必须幂等：行内若有通知去重表则用之，否则建 `t_notify_record(applyNo, eventType)` 唯一键先查后发；**正式申请报文建议携带网银业务流水号**做入站幂等（DEMO 未做，preApplyNo 仅提供部分保护） |

## 4. outbox 生产化

- DEMO 的 `OutboxDispatcher` 用 `@Scheduled` 轮询投递，**生产替换点只有一处**：投递动作改为发 MQ，handler 结构不变；
- 必须保留：事件与业务**同一事务**落表（DEMO 的 `publishAll` 在 @Transactional 用例内）、行 ID 即投递去重键、指数退避、满 5 次死信告警；
- handler 幂等清单（生产必须逐条确认）：
  1. `ApprovalStartedHandler`：round 匹配 + flowId 已存在 → 跳过；
  2. `MasterContractRequestedHandler`：jobRequestId 匹配 + jobSubmitted → 跳过；
  3. `LoiIssuedHandler`：下游（网银）幂等或通知去重表。

## 5. ⚠️ 已知坑（DEMO 实测踩过，生产必看）

1. **MyBatis-Plus `updateById` 默认跳过 null 字段**：聚合"置空"语义（退回发起人清 flowId、重推清 reviewReason）会不落库，导致新一轮审批被幂等跳过。生产要么全局 `mybatis-plus.global-config.db-config.update-strategy=IGNORED`（评估对既有代码影响），要么像 DEMO 仓储实现那样更新分支全列显式 `UpdateWrapper.set`。**任何新字段接入先确认置空场景。**
2. **mapper 扫描**：@MapperScan 只扫启动类所在包；多模块工程必须在启动类显式列 mapper 包名。
3. **PO 必须有 @TableId**（业务号做主键用 `@TableId(type = IdType.INPUT)`），否则 MP 不注入 `selectById` 等内置方法。
4. **H2 写 TIMESTAMP 向秒取整**：DEMO 里 outbox"退避 0 秒=立即可重试"踩过坑（生产 MySQL 无此问题，但保留"到期时间置过去 1ms"的写法无害）。
5. **mock 审批流的同步完成会与 handler 回填 flowId 重入冲突**：生产审批流天然异步，无此问题；写集成测试时用短延迟 + 轮询，不要 0ms 同步。

## 6. 共享上下文（general）治理

- **准入规则**：只放跨产品稳定的共性；渠道差异、产品个性化一律不进 general（保函的渠道差异由保函上下文内的应用层处理器和基础设施适配器承接）；
- **首期同库**：general 作为模块被产品依赖，事务边界不跨服务（受理用例里"中台开户入金 + 聚合落库"同一事务）；
- **微服务化（演进）**：拆出后需补偿策略——①保证金预开成功但受理失败：账户挂起/销户补偿；②签约要素查询失败：受理前置校验失败不落单；③保证金表与产品表的分库事务改本地消息表最终一致。

## 7. 迁移顺序建议

1. 先建 general（签约要素 + 保证金），票据双写切流；
2. L601 各渠道按统一请求契约接入。存量调用切换请求字段时，按渠道核对 `amount` 的单位和扩展字段。持久库先增加可空申请时间列，历史附件仍可按存量格式读取。
3. 开立申请按状态机分段切流：先切"新发起的申请"（submit/accept），再切审批/作业/下柜段，存量在途数据保持旧链路走完；
4. 定时任务改为触发用例；outbox 替换同步调用；
5. 全量观察期：新旧链路并行 1~2 个迭代，状态双轨校验无差异后下线旧代码。
