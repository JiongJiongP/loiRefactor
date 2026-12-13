# L601 预申请 DDD 重构方案（精简版）

> 入口：[LoiPreApplicationController.preApply](../scfploi-demo-adapter/src/main/java/com/scf/ploi/demo/adapter/controller/LoiPreApplicationController.java)

## 1. 重构成了什么样子

```java
@PostMapping("/loi/pre-apply")
public ApiResponse<PreApplyResultDTO> preApply(@RequestBody L601PreApplyVO request) {
    PreApplyCommand command = assembler.toCommand(request);
    return ApiResponse.success(pipeline.execute(command));
}
```

Controller 只剩两行：`assembler.toCommand` 把外部报文翻译成应用命令，`pipeline.execute` 调用用例。所有渠道共用一个入口，差异全部关在应用层内部。

```mermaid
flowchart TD
    A[LoiPreApplicationController.preApply] --> B[L601PreApplyAssembler.toCommand 报文转命令]
    B --> C[StandardPreApplyPipeline.execute]
    C --> D[handlerRegistry.resolve 按 channelCode 选定渠道处理器]
    D --> E[prepareService.prepare 公共预处理]
    E --> F[handler.process 渠道个性化补充]
    F --> G[processService.process 标准后置]
    G --> H[saveService.save 事务保存]
    H --> I[notifyService.notifyIfRequired 按需回执]
    I --> J[返回预申请号 + 状态]
```

## 2. 标准逻辑（所有渠道必经）

[StandardPreApplyPipeline](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/StandardPreApplyPipeline.java) 六步固定，首推和重推走同一条路径：

| 阶段 | 组件 | 职责 |
| --- | --- | --- |
| 路由 | [ChannelHandlerRegistry](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelHandlerRegistry.java) | 按编码选定处理器，未登记抛 `CHANNEL_UNSUPPORTED` |
| 公共预处理 | [StandardPreApplyPrepareService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/StandardPreApplyPrepareService.java) | 校验→换算金额→查客户→查关联→建上下文→通用下载 |
| 渠道补充 | [ChannelPreApplyHandler.process](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelPreApplyHandler.java) | 渠道按需编排公共服务 |
| 标准后置 | [StandardPreApplyProcessService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/StandardPreApplyProcessService.java) | 专属下载→最终校验→补充要素 |
| 保存 | [SavePreApplicationService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/SavePreApplicationService.java) | 查重→聚合迁移→落库→审计（同一事务） |
| 通知 | [PreApplyNotifyService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/notify/PreApplyNotifyService.java) | 有回执动作才分发，否则直接返回标准响应 |

**保存阶段**由应用服务按 `channelCode + channelBizNo` 查重，状态迁移规则集中在聚合 [PreApplicationDO](../scfploi-demo-domain/src/main/java/com/scf/ploi/demo/domain/preapply/model/PreApplicationDO.java) 内：

| 原状态 | 动作 | 结果 |
| --- | --- | --- |
| 无记录 | `apply` | 生成预申请号，进入 `PENDING_CONFIRM` |
| `RETURNED` | `repush` | 沿用原编号，回到 `PENDING_CONFIRM` |
| `PENDING_CONFIRM` | `repush` | 拒绝 `DUPLICATE_PUSH` |
| `CONFIRMED` / `USED` | `repush` | 拒绝 `ILLEGAL_STATE` |

## 3. 渠道差异关在哪：ChannelPreApplyHandler

[ChannelPreApplyHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelPreApplyHandler.java) 是**必选注册**的渠道处理器，一个渠道一个 `@Component`，只重写有差异的两个点，其余沿用默认：

```java
public interface ChannelPreApplyHandler {
    String channelCode();                                  // 路由键
    default BigDecimal interpretAmount(BigDecimal amount) { return amount; }  // 金额单位换算
    default void process(PreApplyContext context) { }      // 编排公共服务
}
```

| 渠道 | 金额换算 | process 编排 | 额外挂载 |
| --- | --- | --- | --- |
| A | 默认 | 查项目 + 查合同 | — |
| B | 分→元 | 查项目 + 查对方基本信息 | 回执通知 |
| C | 默认 | 查合同 | 校验扩展 + 专属下载 + 回执通知 |
| D | 万元→元 | 无 | — |
| E | 默认 | 无 | — |

关键点：**`process` 只做编排，不写业务规则**。它组合的是 [PreApplyProjectService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/PreApplyProjectService.java)、[PreApplyContractService](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/service/PreApplyContractService.java) 这类可复用公共服务，外部调用通过 port 交给基础设施适配器。

## 4. SPI 预留了哪些拓展点

[PreApplyExtension](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/spi/PreApplyExtension.java) 是 SPI 标记接口，由 [PreApplyExtensionRegistry](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/spi/PreApplyExtensionRegistry.java) **显式白名单**登记 4 个能力（不是任意扩展）。每个拓展点按渠道编码匹配，未实现时沿用公共默认逻辑。

| 拓展点接口 | 触发时机 | 默认行为 |
| --- | --- | --- |
| [ChannelValidationExtension](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/spi/ChannelValidationExtension.java) | 公共字段校验后 | 跳过 |
| [CustomerIdentityExtension](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/spi/CustomerIdentityExtension.java) | 解析客户号前 | 用报文 `customerNo` |
| [CustomerRelationExtension](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/spi/CustomerRelationExtension.java) | 查客户存在后查关联身份 | 走 `CustomerQueryPort` |
| [AttachmentDownloadExtension](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/spi/AttachmentDownloadExtension.java) | 标准后置下载阶段 | 通用下载 |

- 渠道 C 的 [ChannelCValidationExtension](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelCValidationExtension.java) 校验 `tradeMode`，[ChannelCAttachmentDownloadExtension](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelCAttachmentDownloadExtension.java) 替换下载来源。

**另有两个非 SPI 的可选挂载点**：`ChannelPreApplyHandler`（必选，见 §3）和 [PreApplyNotifyAction](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/notify/PreApplyNotifyAction.java)（可选回执，按渠道注册，未注册即跳过）。

## 5. 新接入一个渠道，改哪些代码

假设渠道 F 沿用 L601 接口、以分计价、需校验 `extensions.projectNo`、要专属回执：

| 需求 | 做法 | 参考实现 |
| --- | --- | --- |
| 登记 F + 金额换算 | 新增 `ChannelFHandler`，实现 `interpretAmount` | [ChannelBHandler](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelBHandler.java) |
| 校验扩展字段 | 新增 `ChannelFValidationExtension` 实现 `ChannelValidationExtension` | [ChannelCValidationExtension](../scfploi-demo-application/src/main/java/com/scf/ploi/demo/application/preapply/channel/ChannelCValidationExtension.java) |
| 专属回执 | 新增 `ChannelFNotifyAction` 实现 `PreApplyNotifyAction` | [ChannelBNotifyAction](../scfploi-demo-infrastructure/src/main/java/com/scf/ploi/demo/infrastructure/channel/ChannelBNotifyAction.java) |

三者都声明为 `@Component` 并统一返回 `CHANNEL_F`。Controller、管道、命令工厂、聚合保持原样，零改动。

## 6. 对照代码验证

| 想验证的问题 | 测试 |
| --- | --- |
| 同一报文支持不同金额单位、附件与时间保留 | [LoiFullFlowTest](../scfploi-demo-boot/src/test/java/com/scf/ploi/demo/boot/LoiFullFlowTest.java) `l601_sameContractPreservesTimeAndAttachment` |
| 渠道 C 缺扩展字段在写库前停止 | `LoiFullFlowTest.l601_channelCUsesExtensions` |
| 退回重推保留原编号、重复推送停止通知 | [StandardPreApplyPipelineTest](../scfploi-demo-application/src/test/java/com/scf/ploi/demo/application/preapply/StandardPreApplyPipelineTest.java) |
| 公共能力顺序、上下文传递、下载互斥、审计回滚 | [PreApplyContextFlowTest](../scfploi-demo-boot/src/test/java/com/scf/ploi/demo/boot/PreApplyContextFlowTest.java) |

完整业务背景见 [总体设计第 8 节](2026-12-05-scfploi-ddd-demo-design.md)。
