# L601 三方预申请的 DDD 重构方案

## 1. 从 LoiPreApplicationController.preApply 开始

接入方通过 `POST /loi/pre-apply` 推送一笔保函预申请。先看 [LoiPreApplicationController.preApply](../scfploi-demo-adapter/src/main/java/com/scf/ploi/demo/adapter/controller/LoiPreApplicationController.java) 的完整入口。

```java
/** 接收所有渠道共用的 L601 报文，转换为命令后调用标准用例。 */
@PostMapping("/loi/pre-apply")
public ApiResponse<PreApplyResultDTO> preApply(@RequestBody L601PreApplyVO request) {
    PreApplyCommand command = assembler.toCommand(request);
    return ApiResponse.success(pipeline.execute(command));
}
```

这两行代码划出了接口层和应用层的边界。第一行把外部报文翻译成应用命令。第二行调用预申请用例，再把结果包装成统一响应。Controller 无需知道渠道 B 用什么金额单位、渠道 C 多传什么字段，也无需判断一笔已退回的申请能否重推。

重构前，Controller 将 `L601RequestDTO` 直接传入管道，管道调用 `resolver.resolve(...).normalize(raw)`，每个渠道都要负责解析整份报文。实际接入方共用一套 L601 接口，差异集中在少数字段的含义、附加规则和通知方式。**重构把公共字段组装集中到一处，由渠道处理器组合公共服务，适配器负责外部调用，按渠道独立分发通知，把状态变更交给预申请聚合。**

下面沿用 [演示脚本](../scripts/demo.http) 中渠道 B 的申请。它提交的 `applicationId` 为 `DEMO-BIZ-B-1`，`amount` 为 `100000000`，单位是分。跟着这两个字段就能看清整条链路。

## 2. 先看代码结构与调用顺序

```text
LoiPreApplicationController.preApply                         adapter
├─ L601PreApplyAssembler.toCommand                           组装原始命令
└─ StandardPreApplyPipeline.execute                          application
   ├─ ChannelHandlerRegistry.resolve                        选定处理器，复用渠道约定
   ├─ StandardPreApplyPrepareService.prepare                 公共处理，返回 PreApplyContext
   │  ├─ StandardPreApplyValidator                           校验公共字段
   │  ├─ StandardPreApplyCommandFactory.create               金额换算、构造领域值对象
   │  ├─ CustomerQueryPort                                  客户主数据、关联身份
   │  └─ PreApplyAttachmentService                           按需执行通用下载
   ├─ ChannelPreApplyHandler.process(context)                按需组合公共服务
   ├─ StandardPreApplyProcessService.process(context)        核对最终资料，补充申请要素
   ├─ SavePreApplicationService.save(context)                开启保存事务
   │  ├─ PreApplicationRepository.findByChannelBizNo         查询原申请
   │  ├─ PreApplicationDO.apply / repush                     domain，决定状态迁移
   │  └─ PreApplicationRepository.save → OperationLogPort.record
   ├─ PreApplyNotifyService.notifyIfRequired                提交后按需分发额外回执
   └─ PreApplyResultDTO → ApiResponse                       返回银行预申请号和状态
```

项目里的“前置层、标准层、编排层”描述一次请求的**处理阶段**。DDD 分层描述**代码职责和依赖方向**。例如，标准层的查重由应用服务发起，重推规则由领域聚合执行，数据库读写由基础设施实现。三个动作属于同一业务阶段，代码分别放在三个模块中。

| 模块 | 这笔申请中承担的职责 | 代表类 |
| --- | --- | --- |
| `api` | 定义对外请求和统一响应 | [L601PreApplyVO](../scfploi-demo-api/src/main/java/com/scf/ploi/demo/api/vo/L601PreApplyVO.java)、[ApiResponse](../scfploi-demo-api/src/main/java/com/scf/ploi/demo/api/common/ApiResponse.java) |
| `adapter` | 接收 HTTP 请求，组装命令，转换异常 | [L601PreApplyAssembler](../scfploi-demo-adapter/src/main/java/com/scf/ploi/demo/adapter/assembler/L601PreApplyAssembler.java)、[GlobalExceptionHandler](../scfploi-demo-adapter/src/main/java/com/scf/ploi/demo/adapter/controller/GlobalExceptionHandler.java) |
| `application` | 安排处理顺序、事务和渠道扩展，调用聚合与端口 | [StandardPreApplyPipeline](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/StandardPreApplyPipeline.java)、[SavePreApplicationService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/SavePreApplicationService.java) |
| `domain` | 表达预申请的身份、状态和业务约束，声明仓储接口 | [PreApplicationDO](../scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/preapply/model/PreApplicationDO.java)、[PreApplicationRepository](../scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/preapply/port/PreApplicationRepository.java) |
| `infrastructure` | 适配外部调用、模拟外部系统和访问数据库 | [ChannelBAdapter](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/channel/ChannelBAdapter.java)、[PreApplicationRepositoryImpl](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/persistence/PreApplicationRepositoryImpl.java) |

## 3. 第一行代码，为什么要从 VO 转成 Command

`assembler.toCommand(request)` 只做一次全渠道通用的结构转换。金额一直保留接入方提交的原始数值，直到命令工厂按所选渠道的约定换算金额。这样，即使从测试或其他入口直接调用管道，也会执行相同的换算和校验。

| 对象 | 渠道 B 的申请在这里是什么样 | 谁使用它 |
| --- | --- | --- |
| `L601PreApplyVO` | `applicationId = DEMO-BIZ-B-1`，`amount = 100000000` | Controller 和 Assembler 读取接口字段 |
| [PreApplyCommand](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/command/PreApplyCommand.java) | `channelBizNo = DEMO-BIZ-B-1`，金额仍为 `100000000` 分 | 命令工厂读取原始输入 |
| [StandardPreApplyCommand](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/command/StandardPreApplyCommand.java) | 金额为 `Money(1000000.00, CNY)`，客户和期限分别表示为 `CustomerInfo`、`DateRange` | 作为本次申请的只读输入 |
| [PreApplyContext](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/context/PreApplyContext.java) | 标准命令、客户资料、关联客户号、下载结果和 B 补充的项目资料 | 公共阶段创建、渠道阶段补充、保存阶段读取 |
| `PreApplicationDO` | 首推时获得银行侧 `PreApplyId`，进入 `PENDING_CONFIRM` | 聚合维护同一笔申请后续的状态和资料 |
| [PreApplyResultDTO](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/PreApplyResultDTO.java) | 返回 `preApplyNo` 和 `status` | Controller 包装为 `ApiResponse` |

这里有两个容易混淆的概念。

- **两个编号**。接入方的 `applicationId` 映射为 `channelBizNo`，和 `channelCode` 一起标识渠道申请。银行生成的 `preApplyNo` 标识预申请聚合，后续背景审核和正式申请都用它。
- **两种 VO 用法**。项目把 HTTP 请求模型命名为 `L601PreApplyVO`。DDD 里的值对象是 `Money`、`DateRange` 这类带业务约束的对象。使用 DTO 作为接口入参也可以，分层的关键在于应用用例和聚合是否依赖外部报文结构。

## 4. 第二行代码，Pipeline 如何组织标准流程

[StandardPreApplyPipeline.execute](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/StandardPreApplyPipeline.java) 依次执行公共预处理、渠道补充、标准业务处理、事务保存和结果分发。数据库事务由保存服务控制。

```java
// 每个请求路由一次，公共处理和渠道补充使用同一份上下文。
ChannelPreApplyHandler handler = handlerRegistry.resolve(input);
PreApplyContext context = prepareService.prepare(input, handler);
handler.process(context);

// 全渠道必经的资料核对和要素补充在保存事务之前完成。
processService.process(context);
SavePreApplicationService.Result result = saveService.save(context);

// 事务提交后按需分发额外回执，所有渠道共用标准响应。
notifyService.notifyIfRequired(result);
return result.toResultDTO();
```

### 4.1 公共预处理返回了哪些数据

[StandardPreApplyPrepareService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/StandardPreApplyPrepareService.java) 使用注册表选定的处理器，在保存事务外完成公共准备。每个请求都会创建一份新的上下文，首推和重推都重新执行。

| 顺序 | 调用 | 本步结果 |
| --- | --- | --- |
| 1 | [StandardPreApplyValidator](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/validator/StandardPreApplyValidator.java) 和 [ChannelHandlerRegistry](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelHandlerRegistry.java) | 检查渠道是否登记、公共必填项及附件引用。附件可省略，提交时必须有文件 ID 和下载校验码。 |
| 2 | [StandardPreApplyCommandFactory](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/command/StandardPreApplyCommandFactory.java) | 按接入约定换算金额，构造 [Money](../scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/shared/Money.java) 和 [DateRange](../scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/shared/DateRange.java)。公共字段、金额或期限非法时停止，不查询客户。 |
| 3 | [CustomerQueryPort](../scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/preapply/port/CustomerQueryPort.java) | 一次查询同时判断客户存在性并取得客户资料。查无客户抛出 `CUSTOMER_NOT_FOUND`，存在时按客户号和当前渠道查询关联身份。 |
| 4 | `new PreApplyContext(...)` 和 `validateBusiness` | 标准命令、客户资料和 [CustomerChannelInfo](../scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/preapply/model/CustomerChannelInfo.java) 成为上下文的只读部分，随后演示客户状态及签约关系检查。 |
| 5 | [PreApplyAttachmentService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/PreApplyAttachmentService.java) | 无文件时跳过下载。普通渠道将下载结果写入上下文，使用专属下载的渠道留到下一阶段处理。 |

客户及关联信息由 [MockCustomerSystem](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/mock/MockCustomerSystem.java) 返回示例数据。上下文将客户主数据和报文客户名分开保存，避免演示数据覆盖原始申请资料。

### 4.2 各渠道如何复用公共方法

[ChannelPreApplyHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelPreApplyHandler.java) 只声明接入方编码、金额语义、下载方式和 `process` 入口。注册表按编码选择处理器，未登记时返回 `CHANNEL_UNSUPPORTED`，重复登记时启动失败。金额解释和下载策略供预处理使用，`process` 在公共上下文准备好后执行。

| 渠道处理器 | 调用顺序 | 复用点 |
| --- | --- | --- |
| [ChannelAHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelAHandler.java) | 查项目 → 查合同 | 和 B 复用 [PreApplyProjectService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/PreApplyProjectService.java)，和 C 复用 [PreApplyContractService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/PreApplyContractService.java) |
| [ChannelBHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelBHandler.java) | 查项目 → 使用关联客户号查询对方基本信息 → 回填上下文 | 项目查询和渠道专属外呼分别维护 |
| [ChannelCHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelCHandler.java) | 校验交易方式 → 查合同 → 专属下载 | 文件遍历和结果回填与通用下载共用 [PreApplyAttachmentService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/PreApplyAttachmentService.java) |
| [ChannelDHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelDHandler.java)、[ChannelEHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelEHandler.java) | D 将万元换算为元，E 沿用元，两者都使用默认空处理 | 无额外步骤也会进入统一后置校验 |

例如，渠道 B 把 `100000000` 分换算为 `1000000.00` 元，客户关联信息和通用下载结果由预处理准备好。处理器只编排下面三个动作。

```java
// 查询项目，复用关联客户号向接入方查询资料，再写回同一份上下文。
projectService.queryProjectInfo(context);
String partnerNo = context.getCustomerChannelInfo().getPartnerCustomerNo();
context.supplementPartnerInfo(partner.queryBasicInfo(partnerNo));
```

`partner` 是应用层的 [PartnerBasicInfoPort](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/port/PartnerBasicInfoPort.java)。基础设施中的 [ChannelBAdapter](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/channel/ChannelBAdapter.java) 只接收关联编号，返回 [PartnerBasicInfo](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/context/PartnerBasicInfo.java)。适配器无需知道上下文结构或业务顺序。

渠道 C 先声明 `usesCustomDownload() = true` 跳过通用下载。若 `extensions.tradeMode` 为空，处理器返回 `TRADE_MODE_REQUIRED`，合同查询和下载都不会执行。校验通过后，附件服务负责依次处理每份材料，通过 [ChannelCFilePort](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/port/ChannelCFilePort.java) 使用 [ChannelCAdapter](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/channel/ChannelCAdapter.java) 的单文件下载能力，将 [DownloadedFile](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/context/DownloadedFile.java) 列表一次性写回上下文。

### 4.3 哪些步骤必须由所有渠道统一执行

[StandardPreApplyProcessService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/StandardPreApplyProcessService.java) 位于 `handler.process` 与 `saveService.save` 之间。此时渠道资料已经补齐，可以执行预处理阶段无法完成的检查。

1. 若接入方返回的客户号与当前关联身份不符，返回 `CUSTOMER_MISMATCH`。需要基本信息的渠道收到空响应时也会中止。
2. 演示申请金额与项目、合同金额的关系核对。原有金额正数及精度校验仍由 `Money` 执行。
3. 核对附件数量和下载标识。遗漏专属下载和空文件标识都会阻止保存。
4. 通过 [PreApplyEnrichmentService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/PreApplyEnrichmentService.java) 演示补充标准申请要素。

项目、合同、业务金额核对和要素补充只记录日志。外部调用和下载使用模拟结果。保存时只向聚合传递业务字段和原始文件引用，临时资料留在应用层。

### 4.4 保存服务选择动作，聚合决定能否执行

[SavePreApplicationService.save](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/SavePreApplicationService.java) 按 `channelCode + channelBizNo` 查找原申请。记录存在时，应用服务调用聚合的 `repush`，具体状态判断集中在 [PreApplicationDO](../scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/preapply/model/PreApplicationDO.java) 内。

| 查到的原状态 | 聚合动作 | 处理结果 | 审计动作（按需用于通知） |
| --- | --- | --- | --- |
| 无记录 | `apply` | 生成银行预申请号，进入 `PENDING_CONFIRM` | `PRE_APPLY` |
| `RETURNED` 已退回 | `repush` | 沿用原编号，替换申请资料和时间，清空驳回原因，回到 `PENDING_CONFIRM` | `PRE_APPLY_REPUSH` |
| `PENDING_CONFIRM` 待确认 | `repush` | 拒绝重复推送，返回 `DUPLICATE_PUSH` | 无 |
| `CONFIRMED` 已确认或 `USED` 已使用 | `repush` | 拒绝重推，返回 `ILLEGAL_STATE` | 无 |

例如，B 首推成功后立即用相同流水号再发一次，会得到重复推送错误。如果客户经理随后通过 `review` 驳回这笔申请，聚合进入 `RETURNED`，B 就能用原流水号补充资料并重推。**命令表达本次提交的内容，聚合记住这笔申请的历史状态。** 因而同样的输入，在不同状态下可以有不同结果。

### 4.5 保存、通知和 HTTP 响应如何衔接

1. **持久化**。应用服务依赖领域层的仓储接口。基础设施中的 `PreApplicationRepositoryImpl` 调用 [PreApplicationConverter](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/persistence/PreApplicationConverter.java) 在聚合与 PO 之间转换，再由 [PreApplicationMapper](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/persistence/PreApplicationMapper.java) 读写 `t_pre_application`。例如，重推清空驳回原因后，仓储显式将 `review_reason` 更新为 `NULL`。
2. **审计**。保存服务调用 `OperationLogPort.record`，在同一事务中记录操作流水，返回包含聚合和动作的 `Result`。查重和重推到这里已经完成。
3. **按需通知**。[PreApplyNotifyService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/notify/PreApplyNotifyService.java) 从已保存的聚合取得渠道编码，调用 [PreApplyNotifyRegistry.find](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/notify/PreApplyNotifyRegistry.java) 查找 [PreApplyNotifyAction](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/notify/PreApplyNotifyAction.java)。仅匹配到动作时才创建通知上下文。B 用日志模拟异步回执，C 用日志模拟 MQ。A、D、E 无需注册通知动作，直接返回标准响应。
4. **响应**。Controller 返回 `code = SUCCESS`，`data` 包含银行预申请号和 `PENDING_CONFIRM`。业务异常由 `GlobalExceptionHandler` 转为 HTTP 200 的 `BUSINESS_ERROR`，具体业务错误码在 `message` 开头。

> **事务边界**。从 HTTP 入口调用时，公共处理和渠道补充都在保存事务外执行。审计失败会回滚预申请并跳过通知。通知方法在事务提交后同步调用，抛出异常时申请已提交。当前 L601 不使用 outbox，重复请求也会先经过预处理再查重，真实外呼需要考虑重复执行。

## 5. 新接入一个渠道，应该改哪些代码

假设渠道 F 沿用 L601 接口，以分提交金额，要求额外提供项目编号，并希望收到专属回执。在应用层的同一个 Handler 中处理金额和渠道资料，回执由独立通知实现负责。

| 需求 | 修改位置 | 参考实现 |
| --- | --- | --- |
| 登记 F 并将分换算为元 | 在 `application.preapply.channel` 新增 `ChannelFHandler`，实现 `ChannelPreApplyHandler` | [ChannelBHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelBHandler.java) |
| 检查 `extensions.projectNo` | 在 `ChannelFHandler.process` 中读取上下文并校验，按需组合公共服务 | [ChannelCHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelCHandler.java) |
| 演示专属回执 | 按需新增 `ChannelFNotifyAction`，在 `notify` 中记录日志 | [ChannelBNotifyAction](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/channel/ChannelBNotifyAction.java) |

将这两个实现声明为 Spring 组件，并统一返回 `CHANNEL_F`。在上述需求下，Controller、命令工厂、管道和聚合都可以保持原样。如果项目编号还要参与后续审核，就需要进一步设计保存和读取方式，单靠扩展字段校验无法保留它。

## 6. 如何对照代码验证

| 想验证的问题 | 建议查看的测试 |
| --- | --- |
| 同一套报文能否支持不同金额单位，附件和申请时间能否保留 | [LoiFullFlowTest](../scfploi-demo-boot/src/test/java/com/scf/ploi/demo/boot/LoiFullFlowTest.java) 的 `l601_sameContractPreservesTimeAndAttachment` |
| 渠道 C 缺少扩展字段时是否在写库前停止 | `LoiFullFlowTest.l601_channelCUsesExtensions` |
| 客户号缺失或金额精度非法时是否跳过客户查询 | [StandardPreApplyPipelineTest](../scfploi-demo-application/src/test/java/com/scf/ploi/demo/application/preapply/StandardPreApplyPipelineTest.java) 的 `invalidCustomerNo_rejectedBeforeConversionAndLookup` 和 `invalidConvertedAmount_skipsCustomerLookup` |
| 退回重推是否保留原编号，重复推送是否停止通知 | `StandardPreApplyPipelineTest` 的 `repush_fromReturned_backToPendingConfirm` 和 `push_duplicatePendingConfirm_throws` |

另外，[PreApplyContextFlowTest](../scfploi-demo-boot/src/test/java/com/scf/ploi/demo/boot/PreApplyContextFlowTest.java) 通过真实 Spring 事务和独立 H2 库验证公共能力的调用顺序、同一份上下文的传递、下载互斥、统一校验、审计回滚及各渠道的可选通知。

完整业务背景见 [总体设计第 8 节](2026-12-05-scfploi-ddd-demo-design.md)。
