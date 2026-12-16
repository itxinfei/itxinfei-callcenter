# 心飞呼叫（itxinfei-callcenter）需求调研报告

> 调研方式：只读。基于仓库 `trae/agent-8bae1d4f0828a68c` 分支（HEAD `cd39077`，2026-12-15，全仓仅 1 次提交）。
> 证据标注：所有结论后附 `相对路径:行号`；标注「推断」者为读代码推出、未运行验证。
> 版本口径：根 `pom.xml:27` = 1.0.9；README 徽章标注 `v1.0.9 · alpha`。

---

## 0. 一页结论

| 维度 | 结论 |
|---|---|
| **项目定位** | 不是「呼叫中心 TMS」，而是**开源 AI 呼叫中心（Asterisk 22 内核 + AI 与人工同链 + 多租户运营台）**。业务边界 = 话务资源管理、呼入路由、AI/人工外呼、通话记录与质检、工单与客服辅助、租户运营。**无订单/调度/派送/对账等 TMS 业务**，与本团队物流 TMS 无代码或数据耦合。 |
| **产品形态** | 单仓单包单体：`boot` 以 `scanBasePackages` 聚合全部模块（`itxinfei-callcenter-boot/.../BootStartApplication.java:13-15`），`gateway` 为可选微服务形态（9000）；管理端 1 个 Vue SPA 内含「运营后台 / 坐席工作台 / 话务大屏」三套界面，外加独立 H5 软电话入口。 |
| **成熟度（代码）** | **偏高**。话务主链真实可跑：外呼调度真发 `OriginateAction`（`aster/.../OutboundTaskScheduler.java:395`）、AMI 事件落 `call_info`、AGI + AudioSocket 承载 AI 会话、AI 转人工在同一条通道内 `Queue()`（`aster/.../transfer/RealtimeQueueTransfer.java:20-40`）。全仓 523 个 REST 端点、99 个测试类 / 676 个 `@Test`、`main` 目录 `TODO/FIXME` 计数为 0。 |
| **成熟度（需求）** | **偏低，是本项目最大的风险面**。仓库内**没有任何 PRD、接口清单、数据字典、状态机说明或验收总纲**；README 第 356 节点名引用的 12 篇内部文档 + 代码/脚本里另行引用的 7 篇编号文档（`docs/00`–`docs/64`）**全部不在仓库**，`docs/` 下仅剩 1 个 `*.md`。 |
| **最大缺口（按影响排序）** | ① **需求与验收基线整体缺失**：无法据仓库核实「该做成什么样」，只能反推「已经做成什么样」；② **真实外线未验收**：SIP 中继 🟡 待真线，呼入/外呼仅有 SIPp 模拟证据，且线路商未配置时**静默降级为 `mock`**；③ **租户粒度不一致**：AI 提示词全局、MaxKB 知识库无租户隔离、账号配额校验为死代码、README 声称的「跨租户写 401」实测口径为 403/不可见；④ **坐席端能力缺口**：无独立坐席 App，工作台无「接听/示忙」，H5 软电话无转接/保持/会议；⑤ **文档与代码口径系统性失真**：模块数、页面数、路由数、占位页清单、启动端口均对不上。 |
| **建议动作** | 需求侧先补齐「接口清单 + 数据字典 + 状态机 + 验收总纲」四件套并回填仓库（当前全靠内部文档）；开发侧在需求锁定前不新增业务功能，只做口径纠偏与 P0 缺口闭环。 |

---

## 1. 需求资料盘点

### 1.1 仓库内实际存在的文档

| 文档 | 覆盖范围 | 版本/日期 | 性质 | 证据 |
|---|---|---|---|---|
| `README.md`（26 KB） | 定位、硬指标、模块全景、坐席上手、8 种对接、架构、快速开始、进度、实测记录、路线图 | 徽章 v1.0.9；文中日期最新至 2026-12-05 | **事实上的需求主文档**（但对内文档清单只列名字） | `README.md:1-433` |
| `README.en.md`（2.3 KB） | 英文简介 | 无版本号 | 宣传 | `README.en.md:1-60` |
| `DESIGN.md`（205 行） | 设计令牌、间距、圆角、字号、五态、布局禁令、后台体验冻结约定 | 条款日期 2026-11-26 / 11-27 / 12-02 | **UI 设计规范（非需求）**，前端唯一真源 | `DESIGN.md:1-206`；`DESIGN.md:180` 冻结节 |
| `CONTRIBUTING.md` | 环境（JDK 25）、11 个模块列表、提交规范、代码约束 | 无日期 | 工程规范 | `CONTRIBUTING.md:1-60` |
| `SECURITY.md` | 漏洞渠道、支持范围、部署前必做 | 无日期 | 安全政策 | `SECURITY.md:1-40` |
| `CHANGELOG.md` | 仅 1 条：`fc63e7d3｜2026-12-12｜脚本跟进新库名` | 2026-12-12 | 近乎空壳 | `CHANGELOG.md:1` |
| `CODE_OF_CONDUCT.md` | 行为准则 | 无日期 | 治理 | — |
| `itxinfei-callcenter-admin-web/README.md` | 前端技术栈、启动、页面清单（含状态列）、目录约定 | 数字已过期 | 前端说明 | `admin-web/README.md:63-95` |
| `itxinfei-callcenter-admin-web/AGENTS.md` | 后台交互冻结清单（18 条）+ UI 硬约束 | 引用 `docs/21` | 前端改动门禁 | `AGENTS.md:1-40` |
| `itxinfei-callcenter-admin-web/FRONTEND-STACK.md` | 前端版本定版与升级台账 | 2026-12-02 冻结 / 12-03 实测 | 版本台账 | `FRONTEND-STACK.md:1-40` |
| `scripts/test/loadtest/README.md` | 压测方法与基线结论 | 引用 `docs/16` | 测试说明 | `loadtest/README.md:118` |
| `aster/src/main/python/{asr,tts,vllmomni}/README.md` | 三个 AI 边车（Dockerfile/compose/env） | 无版本 | 部署说明 | `aster/src/main/python/*/README.md` |
| `docs/images/brand/README.md` | 品牌物料说明 | — | 素材 | `docs/images/brand/README.md` |
| `ui-layout.json`（301 行） | 45 条路由的布局门禁声明（`table`/`waitUntil`/`selectors`/`expect`） | 无日期 | **验收脚本配置**，非需求 | `ui-layout.json:1-301` |

### 1.2 被引用但仓库内缺失的文档（19 篇编号文档 + 2 个物料）

| 引用位置 | 被引文档 | 影响 |
|---|---|---|
| `README.md:362` | `docs/00` 文档索引与完成度总表 | 唯一的总索引，缺失导致无法定位任何内部资料 |
| `admin-web/src/views/placeholder/index.vue:21` | `docs/02-管理端接口清单.md` | 接口契约无真源；前端 188 个 URL 无文档 |
| `scripts/test/loadtest/README.md:118` | `docs/16-模拟压测工具与首轮基线.md` | 压测结论无法复核 |
| `scripts/dial-microsip.ps1:1` | `docs/17 §2.8` MicroSIP 基线 | 仓库内也**无 `docs/MicroSIP-3.23.6/` 目录**（`README.md:120` 称「仓库自带免安装副本」）→ 文档不符 |
| `README.md:364` / `.gitignore:132` | `docs/18-测试账号与人工测试手册.md` | 测试账号无来源 |
| `README.md:365` / `.gitignore:132` / `scripts/*.ps1:9-10` | `docs/19-账号与密码总表.md`（§2.3） | 脚本默认凭据无法追溯 |
| `DESIGN.md:182,206` / `AGENTS.md:3` | `docs/21-后台体验优化计划.md` | 冻结约定的逐条依据缺失 |
| `README.md:366` | `docs/31` RuoYi-Cloud-Plus 6.1 迁移方案 | 底座来源与迁移债无记录 |
| `README.md:367` | `docs/38` H5 与 SIP 客户端接入 | 接入契约无文档 |
| `README.md:368` / `README.md:209` | `docs/39-呼叫控制API-2026-11-25.md` | **对外 REST 呼叫控制无接口文档**（8 种对接方式之一） |
| `README.md:369` | `docs/40` 坐席状态与设备注册手册 | 坐席状态语义无文档（代码为 OFFLINE/IDLE/BUSY/REST/AFTER_CALL） |
| `README.md:370` | `docs/41` 通话记录与录音链路 | CDR/录音链路无文档 |
| `quality/.../QualitySampleServiceImpl.java:246` | `docs/42` 质检评分口径（≥90） | 质检规则无文档 |
| `README.md:371` / `admin-web/README.md:102` | `docs/46-命名规范.md` | 命名约定无文档 |
| `README.md:108,341` | `docs/54-L6并发压测基线与88故障记录-2026-12-05.md` | **容量结论（200 路/300 路拐点）无原始记录** |
| `README.md:373` | `docs/55` Webhook 事件订阅验收与修复 | Webhook 无验收文档（代码仅 7 类事件） |
| `scripts/e2e/call-control-e2e.ps1:2` | `docs/58`（C2–C6 用例） | E2E 用例口径无文档 |
| `README.md:373` 区块外 | `docs/64`（文中另引） | — |
| `.gitignore:147,199` | `/docs/README.md` 被加白名单 | **该文件并不存在** → 白名单指向空文件 |
| `README.md:120` | `docs/MicroSIP-3.23.6/` | 目录不存在（`.gitignore:116` 明确排除） |

### 1.3 盘点结论

1. **需求资料为零**：`find` 全仓无 `*requirement*` / `*prd*` / `*需求*` 文件；`docs/**/*.md` 被 `.gitignore:146` 整体排除，仅 `!/docs/README.md` 与 `!/docs/README.en.md` 两条反向规则，而这两个文件都不存在。
2. **README 是唯一可用的需求入口**，但它是**宣传 + 进度**混合体，不含字段级、规则级、异常分支级描述，无法直接转成验收用例。
3. **验收资料以脚本形式存在**：13 个 `scripts/verify-*.ps1` + `scripts/e2e/call-control-e2e.ps1` + `scripts/verify/l7-real-call.sh`，其中 `verify-multitenant.ps1` 有 26 个 `Record` 断言（README 仍写「21 项」）。**脚本即验收**，但没有对应的用例说明文档。
4. `docs/` 目录实际内容 = 官网静态站（`index.html` 74 KB）+ 三端静态演示（`docs/demo/{admin,screen,agent}`）+ 49 张截图 + 品牌物料。**与「需求文档」无关**。

---

## 2. 模块功能清单与实现状态

> 状态定义：**已实现**＝有真实业务编排且前后端通；**部分实现**＝主链通但有明确缺口；**仅前端**＝界面可操作但无后端或仅静态演示；**未实现**＝代码/文档声明存在但缺失；**文档不符**＝文档与代码口径冲突。
> 规模基线：全仓 523 个 `@*Mapping`；`aster` 独占 285 个（40 个 Controller）；前端 48 条路由 / 45 个业务页、44 个 API 模块 / 347 个请求函数 / 188 个唯一 URL。

### 2.1 话务资源域（坐席 / 技能组 / 队列 / 分机）

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| 坐席 CRUD、工号、分机绑定、并发数、启停 | 已实现 | `aster/.../controller/SeatController.java:50-96`；前端 `calling/seat/index.vue:198-572` | 17 个端点 |
| 坐席状态机与流水 | 已实现 | `aster/.../constants/SeatStatusEnum.java:18-22`；唯一出口 `CallSeatServiceImpl.java:248` | 五态：0 离线/1 空闲/2 通话中/3 小休/4 话后处理；**无独立「示忙」**，业务上以 REST(3) 承担 |
| 状态由 AMI 事件驱动（通话中 / 话后处理） | 已实现 | `aster/.../listener/SeatStatusSyncListener.java:445,464` | 桥接→BUSY，挂断→AFTER_CALL，超时回落 IDLE `:371-373` |
| 卡死状态人工复位 | 已实现 | `CallSeatServiceImpl.java:284-299` | 主管动作 |
| 技能组 / 队列物理下发（写 `queues`/`queue_members` + `queue reload all`） | 已实现 | `aster/.../support/QueueProvisioner.java:103,148` | 真实 Asterisk 实时表 |
| 小休与队列 `paused` 联动 | 已实现 | `support/SeatQueueAvailability.java:55-57` | — |
| 分机下发（`ps_endpoints`/`ps_auths`/`ps_aors`） | 已实现 | `support/ExtensionProvisioner.java:129,194` | — |
| 坐席排班 / 班次 | 已实现（CRUD） | `SeatScheduleController.java` 4 端点；`SeatShiftController.java` 6 端点 | 无自动排班算法 |
| 坐席 SIP 凭据下发（UDP + WebRTC 双套） | 已实现 | `SipClientProfileVO.java:58-64`；`SeatController.java:142` 重置 | 桌面 MicroSIP 与 H5 两套凭据互不冲突 |

### 2.2 号码与线路域

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| 号码 / 号码池 / 取号轮询 | 已实现 | `CallNumberPoolServiceImpl.java:181` | 前端双 Tab `calling/number/index.vue:83,238` |
| DID 归属与呼入 DID 守卫 | 已实现 | `aster/.../handler/AgiHandler.java:105-121` | 拒绝时「不录音、不应答」 |
| 中继下发（`ps_endpoints`） | 已实现 | `support/TrunkProvisioner.java:60,140` | — |
| 线路供应商三实现（SIP 直连 / HTTP API / Mock） | 已实现 | `service/line/LineProviderRegistry.java:30-53` | **风险：`provider` 未配置时静默置 `mock`（`:47`）**，生产会「以为在拨真线」 |
| 出局号码前缀 / 前置 0 处理 | 已实现 | `OutboundTaskScheduler.java:384-388` | — |
| 端点注册状态实时查询 | 已实现 | `internal/ami/service/AmiPJSipService.java:125` | 依赖 AMI |
| 运营商真实中继联调 | **未实现（待真线）** | README 自评 🟡 `README.md:189` | 无真实外线验收记录 |

### 2.3 呼入与 IVR 域

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| `call_route` 号码路由匹配 | 已实现 | `CallRouteServiceImpl.java:133` | 支持正则、优先级 |
| 呼入分派（坐席 / 技能组 / SIP / IVR） | 已实现 | `support/InboundRouteDispatcher.java:83,228` | DID 归属优先 |
| IVR 解释执行器（16 种节点） | 已实现 | `handler/nodes/NodeState.java:43-69`；节点定义 `pojo/UserIntent.java:133-613` | 单循环推进，挂断退出 |
| 节点处理器（15 个 granter） | 已实现 | `handler/nodes/granter/` | 有引擎级单测 `IvrNodeExecutionTest` |
| 流程环检测 | 已实现 | `src/test/.../IvrFlowServiceImplCycleTest.java` | — |
| IVR 流程可视化编排（节点编辑器） | **部分实现（文档不符）** | 前端 `ivr/flow/index.vue:860-991`：两个 Tab「节点编排 / JSON 源码」，「节点编排」是**纵向有序列表 + 右侧表单**，分支连线需手写 JSON `:967-975` | 宣传语「IVR 可视化编排」与实现不符；`README.md:320` 自评 🔵 规划中，但页面已存在 → **三处口径不一致** |
| 流程 JSON 坐标渲染 | 未实现 | 注释称「保留画布坐标」`ivr/flow/index.vue:975` | 后端有坐标字段，前端不画 |

### 2.4 外呼域

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| 任务 CRUD / 启动 / 暂停 / 结束 | 已实现 | `OutboundTaskController.java:35-137`；`OutboundTaskServiceImpl.java:202-260` | 进行中禁改、有拨打中号码禁删 |
| 号码导入去重 / 进度统计 | 已实现 | 同上 + `calling/outbound/index.vue:141,385,425,524` | — |
| 调度器真发 Originate（进程内 `@Scheduled` 5s） | 已实现 | `support/OutboundTaskScheduler.java:142-144`（调度）、`:395-423`（`OriginateAction`） | 非独立进程；AMI 断连则整轮跳过 `:150-153` |
| 并发 / 间隔 / 时间窗 / 预测拨号 | 已实现 | `:432-450` 预测拨号；`:469-476` 线路配比轮换 | — |
| 时序控制原本在 DB，多实例靠 Redisson 锁 | 已实现 | `:235-243` | — |
| 禁呼（DNC）命中跳过且不占并发 | 已实现 | `:270-279` | 与 DNC 模块联动 |
| 无待办自动结束任务 | 已实现 | `:315-319` | — |
| **号码卡在「拨打中」回收** | 已实现但有边界缺陷 | `dbs/dao/ivr/mapper/OutTaskCallMapper.java:122-130`：`WHERE status=2 AND call_time IS NOT NULL AND call_time < threshold`，阈值 60 分钟 | **`call_time` 为空的记录永不回收**（Originate 成功但未写 `call_time` 即永久占并发）——推断为 README「卡 `status=2`」的残留成因；阈值 60 分钟对客服外呼明显过长 |
| 回调补呼 | 部分实现 | `OutboundCallbackService` | 无重呼策略配置界面证据 |
| 真实外线拨出验收 | **未实现（待真线）** | `README.md:347` P0 | 仅有 SIPp 模拟 |

### 2.5 AI 智能体域

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| 无大模型 Key 可启动（自动配置按厂商排除） | 已实现 | `boot/.../AiAutoConfigGuard.java:25-96` | 退化规则匹配；`/model/ai-status?probe=true` 真实探活 `CallModelServiceImpl.java:287-345` |
| 模型 / 音色 / 提示词 / VAD / 打断 / 静默 / 挂机语 | 已实现 | `realtime/` 会话链；`RealtimeModelSession.java:49,59,87` 声明能力边界 | — |
| AGI + AudioSocket 承载 AI 通话 | 已实现 | `internal/agi/AGIServer.java:21-40`；`internal/media/AudioSocketServer.java:31-43`（端口 18091） | 脚本 `call.agi` / `callout.agi` |
| **AI 转人工不换通道** | 已实现 | `realtime/transfer/RealtimeQueueTransfer.java:20-40`，调用点 `RealtimeSessionRunner.java:94` | 坐席挂断后同通道回切 AI |
| 知识库检索（向量 / 关键词 / 混合） | 已实现（依赖外部 MaxKB） | `realtime/knowledge/retriever/impl/`；`AgentKnowledgeController.java` 7 端点 | 上传/分片/向量化**不在本仓库** |
| 技能（HTTP 工具调用） | 已实现 | `realtime/skill/engine/SkillActionExecutor.java:253` | — |
| TTS 预生成 / 语音文件 | 已实现 | `tripartite/dashscope/DashScopeCosyVoiceTtsClient.java:125` | 前端 `calling/voice/index.vue:377-470` 轮询 |
| 提示词按租户定制 | **未实现** | `AiPromptDO.java:23`（表无 `tenant_code`，注释写明全局配置） | aster 侧 64 个 `@Table` 中 53 个 `extends TenantEntity`，缺租户列的 11 个＝提示词、`PhonePlaceDO` + 9 张 Asterisk realtime 表（`AsteriskCdrDO`/`EndpointsDO`/`AorsDO`/`AuthsDO`/`ContactsDO`/`RegistrationsDO`/`TransportsDO`/`EndpointIdIpDO`/`QueueMembersDO`） |
| 知识库租户隔离 | **未实现** | `maxkb/.../MaxKBProperty.java:7-25`，workspace 硬编码 `default` | 全租户共用一个 MaxKB 账号 |
| 通话摘要 + 意向等级 | 已实现 | `CallSummaryServiceImpl.java:91-146` | 前端只可重生成，不可编辑 |

### 2.6 话单、录音、质检域

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| AMI 事件落 `call_info` | 已实现 | `CallRecordRecorder.java:84,121` | — |
| 原生 `cdr` 对账补段 | 已实现 | `CdrRecoveryService.java:203-207` | 注意：业务表**无** `disposition/billsec` 列，仅 Asterisk 原生 `cdr` 有 |
| 录音（`mixMonitor`）与回传白名单 | 已实现 | `AgiHandler.java:132`；白名单 `application.yml:401-412` | — |
| 转写 + 大模型五维质检 | 已实现 | `RecordTranscriptServiceImpl.java:192`；`CallQualityServiceImpl.java:354-384` | — |
| 质检抽检任务 / 申诉复核 | 已实现 | `QualitySampleController.java` 6 端点；`CallQualityController.java:78-110` | quality 与 quality-sample 是两套实体 |
| 多轮次对话留存（turn） | 已实现 | `CallRealtimeTurnDO.java:44`；`RealtimeTurnRecorder.java` | 前端话单详情展示 |
| 服务评价 | 部分实现 | `calling/eval/index.vue:40,62,163` | 只有设置 + 记录查询，**无问卷/评价项配置** |

### 2.7 监控、报表、工单、客户

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| 实时监控 / 强挂 / 监听耳语强插 | 已实现 | `CallMonitorServiceImpl.java:57-107`；`calling/monitor/index.vue:217,307` | 数据源＝工作台看板 + 进程内会话注册表，**不查 AMI、不推送**（`:30-39` 注释） |
| 话务大屏 | 已实现（只读） | `support/CallWallboardService.java:44`；`wallboard.vue:18,36` | 前端定时刷新 |
| 多实例聚合 / 跨实例强挂 | 已实现 | `CallMonitorServiceImpl.java:100-127`；`RealtimeSessionDirectory.java:86-87` | Redis 15s 续租 `:150-162` |
| 实时性 | 部分实现 | 前端 SSE（`apis/callControl.ts:100-147`）+ 快照轮询（monitor 10s / workbench 8s） | 无 WebSocket 业务通道；SSE 仅作「有变更」信号 |
| CDR 多维报表 / CSV 导出 | 已实现 | `CallCdrServiceImpl.java:417,475` | 前端 `calling/report` 为聚合只读页（516 行） |
| SLA 报表 | 已实现（只读） | `CallSlaServiceImpl.java:45`（取 `call_queue_event`） | 无 SLA 目标配置 |
| 坐席工时 | 已实现（只读） | `CallCdrServiceImpl.java:264` | — |
| 工作台 | 部分实现 | `calling/workbench/index.vue:488`（签入/签出/恢复）、`:355`（保持/挂断）、`:426`（盲转/咨询/会议）、`:513`（SSE） | **无「接听」与「示忙」按钮**：接听须在话机/软电话完成（`:370-375` 提示），示忙只能去坐席管理改（`seat/index.vue:493`） |
| 工单（1 待派 / 2 处理中 / 3 已关闭） | 已实现 | `support/CallTicketService.java:52-54,184-293` | 派单/认领/关闭全写 `call_ticket_log`；语音信箱与质检低分可自动建单 |
| 客户档案 / 来电自动建档 | 已实现 | `support/CallCustomerService.java:159` | — |
| 来电弹屏 | 已实现 | `ScreenPopController.java`；`apis/screenPop.ts` | — |
| 站内通知 | 部分实现 | `calling/notify/index.vue:51,91,113` | 只读 + 已读，**无发送/模板配置** |

### 2.8 平台、租户、权限

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| 登录（密码 / 图形码 / 短信 / 刷新令牌） | 已实现 | `auth/.../granter/PasswordTokenGranter.java:37`、`CaptchaTokenGranter.java:26`、`PhoneTokenGranter.java:30` | `POST /auth/login` `AuthController.java:73,92` |
| JWT + Redis 会话、多端登录策略 | 已实现 | `JwtUtil.java:119-140`；`LoginLimitEnum.java:18-26`；`AuthController.java:121-141` | NONE/ONE/SQUEEZE；无滑动续期 |
| 失败锁定 | 部分实现 | `PasswordTokenGranter.java:66-124` | 达阈值**只加验证码，不硬锁** |
| SSO / 微信 / OAuth 登录 | **未实现** | 全仓 grep 无命中 | `OtherCodeTokenGranter.java:24,38` 抛「暂不支持」 |
| 网关鉴权与 401/403 | 已实现 | `gateway/.../filter/AuthFilter.java:85-91,189-207`（order 888）；单体复刻 `boot/.../AuthFilter.java:101-113` | 路由表在 Nacos，不在仓库 |
| 网关限流 / 黑名单 | **未实现** | 全仓无实现；Sentinel 在 boot 被关闭 `application.yml:67-68` | — |
| RBAC（用户/角色/功能/菜单/机构/岗位/字典/参数） | 已实现 | `UserController.java:76-286`；`RoleController.java:49-104`；`FunctionController.java:56-257`；`OrgController.java:65-181` | 21 张 `tb_core_*` 表 |
| 功能码生成（`@Function` → 库） | 已实现 | `FunctionGenerate.java:42-73`；同步入口 `FunctionController.java:147-153` | 前端功能码清单 `consts/menu.ts:38-159` |
| 按钮级权限校验 | **部分实现（配置关闭）** | AOP `FunctionAuthAspect.java:46-90`，但 `boot/.../application.yml:338-341` `enable-function: false` | 实际仅 URL 级 + 前端 `v-permission`（26 处 / 8 个文件） |
| 数据权限（五类） | 已实现 | `DataScopeHandler.java:108-199`；`DataScopeConstant.java:13-29` | ALL/OWN/OWN_ORG/OWN_ORG_CHILD/CUSTOM |
| 租户隔离（MyBatis-Flex `tenant_code`） | 已实现 | `MybatisFlexConfig.java:162`；`CallcenterTenantHandler.java:33-49` | 已登录但无租户 → 注入 `__itxinfei-callcenter_no_tenant__` 占位（`:20-22`），**结果为空而非报错** |
| 停用租户 403 | 已实现 | `aster/.../config/TenantScopeFilter.java:22-63`（含 `renderForbidden`） | 平台路径 `/platform/**`、`/core/tenant/**` 放行 |
| 租户创建（默认机构/角色/字典/管理员） | 已实现 | `TenantServiceImpl.java:151-216,225-247` | **不初始化队列/分机/号码** → 新租户话务资源需另配 |
| 账号配额校验 | **未实现（死代码）** | `CoreUserServiceImpl.java:516-525`：配额判断位于 `if (Fc.isNull(tenant)) { 抛异常; ... }` 内，紧跟抛异常后 → 永不执行 | 单建用户不拦截，仅批量导入生效 `:344-350` |
| 套餐 / 并发 / 存储配额 | **未实现** | `CoreTenant.java:39-66` 无套餐字段；额度靠 DESede 授权码 `TenantConstant.java:41-64` | 只有「账号额度 + 到期时间」 |
| 跨租户「进入租户」 | **未实现** | grep `impersonate/switchTenant/enterTenant` 无命中 | 有「作用域令牌」机制（`PlatformTenantServiceImpl.java:126`），但非运营代登录 |
| 平台审计 | 已实现（分页只读） | `PlatformTenantServiceImpl.java:181` | — |
| 租户删除资源守卫 | 已实现 | `TenantBusinessDataGuard.java:20-36` | 有业务数据禁删 |

### 2.9 集成、通知、开放能力

| 功能 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| Webhook 订阅 + HmacSHA256 签名 | 已实现 | `support/WebhookDispatcher.java:60`；`constants/WebhookEventEnum.java:15-33` | **7 类事件**：call.begin / call.hangup / call.summary.ready / call.transcript.ready / queue.join / queue.leave / queue.abandon |
| Webhook 失败重试 | 部分实现 | `WebhookDispatcher.java:37` | **不自动重试**，需手工 retry；前端有日志抽屉 `webhook/components/WebhookLogDrawer.vue` |
| 对外 REST 呼叫控制（originate/hangup/transfer/events） | 已实现 | `CallControlController.java:46-160`；真连 AMI `CallControlServiceImpl.java:184-1767` | 17 端点；对应 README 第 7 节方式 6 |
| AMI 事件增量流（`afterId`） | 已实现 | `GET /call-control/events` | 前端未接入（`/call-control/calls`、`/events` 无入口） |
| 开放平台（AppKey / 签名 / 限流） | **未实现** | 全仓无 appkey/nonce 机制 | 4 个 `-api` 子模块是**内部 Feign 契约**（`UserClient.java:15` 等），非对外 REST |
| 外部 MaxKB 联调 | 已实现（外部依赖） | 配置 `application.yml:576-584` | Dockerfile 端口 9010 与实际 9011 漂移 |

### 2.10 管理端与端形态

| 项 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| 运营后台 SPA | 已实现 | `router/index.ts:7-297`，48 条 path / 45 个业务页全部绑定真实组件 | 与 README「13 个真实页面」不符 → **文档不符** |
| 页面是否接真实接口 | 已实现 | `src/apis/` 44 模块 / 347 函数 / 188 唯一 URL；抽查 5 条均命中后端 | 后端有前端无入口的 6 条：`/call-control/calls`、`/call-control/events`、`/cdr/{id}/messages`、`/cdr/{id}/transfers`、`/record/upload`、`/voice/dispatch` |
| 占位页 `views/placeholder` | **未实现（死代码）** | 全仓 grep 无引用 | 但 `admin-web/README.md:75-77` 仍写 `ivr/flow`、`ivr/model`、`ivr/knowledge`、`/system/*` 为占位页 → **文档不符** |
| 菜单与页面权限 | 已实现 | 静态树 `consts/menu.ts:38-159`；URL 门禁 `router/index.ts:330-333`；侧栏过滤 `BasicLayout.vue:43-49` | 菜单**前端静态**，后端 `/core/menu` 只用于汇总已授权码（`utils/permission.ts:39-59`） |
| H5 软电话 | 部分实现 | `src/softphone/main.ts:137-235`（sip.js 0.21）；`softphone.html:33-46` | 支持注册/呼叫/接听/挂断，**不支持转接/保持/会议** |
| 桌面软电话（MicroSIP 便携版） | **未实现（物料缺失）** | `README.md:120` 称「仓库自带」；`docs/MicroSIP-3.23.6/` 不存在 | 坐席上手路径断裂 |
| 话务大屏 | 已实现（同 SPA 页） | `calling/monitor/wallboard.vue` | `docs/demo/screen` 为另写静态演示 |
| 坐席独立 App | **未实现** | 无独立前端工程；坐席能力寄生在 admin-web | 三端演示（后台/大屏/坐席）共用 1 个 SPA |
| 样式门禁 | 已实现 | `stylelint.config.mjs:16-58`；`scripts/ui-style.mjs` + 基线 33 条；`scripts/check-shell-width.mjs` | `npm run build` 三段门禁 |
| 前端单测 | **未实现** | 无 vitest/jest | 仅 Playwright 3 spec / 15 test，跑 mock（`e2e/paths.spec.ts:5-9` 自陈） |
| 三个 AI 边车（ASR / TTS / vLLM Omni） | 部分实现 | `aster/src/main/python/{asr,tts,vllmomni}` 各带 Dockerfile/compose/env | 与 DashScope 云 API 并存，本地部署路径无验收记录 |

### 2.11 部署与工程化

| 项 | 状态 | 代码证据 | 备注 |
|---|---|---|---|
| 单体启动（boot 9010） | 已实现 | `boot/.../application.yml:3`；`BootStartApplication.java:13-15` | README 快速开始写 `http://127.0.0.1:9999`（`README.md:267`）→ **端口文档不符** |
| 微服务形态（gateway 9000 + 9001-9004/9011） | 已实现（可选） | 各模块 `application.yml:2` | 两套形态并存，切换口径无文档 |
| Docker 镜像 | 已实现 | 15 个 Dockerfile（10 Java + 3 Python + Asterisk + SIPp） | — |
| CI | 已实现 | `.github/workflows/ci.yml:8-48`（后端编译+单测 / 前端类型+E2E）；`verify.yml` self-hosted 12 步；`deploy-cf-pages.yml` | CI 注释写「根 pom 12 个自研模块」，README 写 17 → **三处口径不一（实际 21 个 module 声明 / 22 个 pom）** |
| 建库与种子 SQL | **未实现（仓外）** | 全仓 0 个 `.sql` | README 第七节列出 7 个脚本与外网不可得；表结构只能从 91 个 `@Table` 反推 |
| 数据库迁移工具 | **未实现** | 无 Flyway / Liquibase | 升级靠人工增量脚本 |
| `.env.example` 完整性 | **文档不符** | `.env.example:1-48` 缺 `ITXINFEI_CALLCENTER_JWT_SECRET`（yml 无默认值 `:160`）、`REDIS_PASSWORD`、`MAXKB_*`、`ITXINFEI_CALLCENTER_FILE_DES_KEY`（`:468`） | 缺 JWT secret 会直接起不来 |

---

## 3. 角色与端

| 角色 | 权限边界 | 主要界面 / 入口 | 代码证据 |
|---|---|---|---|
| 平台超级管理员（ROOT_ID=1） | 跨租户：租户增删改、授权、平台审计；业务数据仍受 `TenantScopeFilter` 限定为令牌租户 | `/platform/tenant`；`/system/*` | `RoleConstant.java:13`；`TenantController.java:80-138`；`TenantScopeFilter.java:47-57` |
| 租户管理员（建租户时内置角色） | 本租户用户/角色/机构/参数/字典 | `/system/*` | `TenantServiceImpl.java:167-175` |
| 运营主管 / 班组长 | 坐席、技能组、线路、号码、路由、外呼、监控（监听/耳语/强插/强挂）、质检抽检 | 运营后台全部 `calling/*` | `calling/monitor/index.vue:217,307` |
| 坐席 | 本人工作台：签入/签出、呼叫、保持、盲转、咨询转、三方会议、话后处理 | `/calling/workbench`；H5 `/softphone.html`；桌面 MicroSIP | `workbench/index.vue:488,355,426` |
| AI 智能体 | 无界面角色：直连号 `8888` 接听，按提示词/知识库/技能应答，可转人工 | AGI `call.agi` + AudioSocket | `AgiHandler.java:54,141-142` |
| 大屏 / 只读看板 | 仅读 | `/calling/monitor-wallboard` | `wallboard.vue:18` |
| 外部业务系统 | REST 呼叫控制 + Webhook 订阅 | `/call-control/*`；`POST` 回调 | `CallControlController.java:46-160`；`WebhookDispatcher.java:60` |
| 运营商 / SIP 客户端 | 标准 SIP（UDP 5060 / WSS 8092-8093） | MicroSIP、硬话机、baresip | `application.yml:402-418` |

**端形态结论**：产品实际只有 **1 个 Web 应用（admin-web）+ 1 个 H5 软电话 + 桌面 SIP 话机（物料缺失）**。`docs/demo/{admin,screen,agent}` 的三端是另写的静态演示（`<title>` 分别为「运营后台 / 话务大屏 / 坐席工作台」，`.gitignore:202` 加白），**容易被误读为三个独立产品端**。

---

## 4. 关键状态与规则

| 状态机 | 取值 | 定义位置 | 流转与规则 | 风险 / 待澄清 |
|---|---|---|---|---|
| 坐席 | `0 离线 / 1 空闲 / 2 通话中 / 3 小休 / 4 话后处理` | `SeatStatusEnum.java:18-22` | 签入→IDLE（`CallSeatServiceImpl.java:498`）；签出→OFFLINE（`:513`）；恢复→IDLE（`:528`）；AMI Bridge→BUSY（`SeatStatusSyncListener.java:445`）；Hangup→AFTER_CALL（`:464`）；话后超时→IDLE（`:371-373`）；小休→队列 paused（`SeatQueueAvailability.java:57`） | **无「示忙」独立态**，泄露到 REST；话后处理时长是否可配无文档 |
| 外呼任务 | `0 未开启 / 1 开启 / 2 结束` | `TaskStatusEnum.java:18-20` | `0→1` 原子占位 `status=0 AND auto_started=0`（`OutTaskMapper.java:52-56`）；`1→2`（`:76-81`）；无待办自动结束（`OutboundTaskScheduler.java:315-319`） | 定时任务「已到开始日期且从未启动」才自动拉起（`:189-211`）→ 手工暂停后不再自动恢复？待澄清 |
| 外呼号码 | `0 未拨打 / 1 已拨打 / 2 拨打中` | `OutCallStatusEnum.java:17-19` | 抢占 2（`OutTaskCallMapper.java:23-29`）；`2→1` 回写（`:78-85`）；Originate 失败恢复（`:66-72`）；异常回收 `2→1` + `call_result=9999`（`:122-130`） | 回收条件含 `call_time IS NOT NULL` → **无 call_time 者永久占用并发**；阈值 60 分钟 |
| CDR / 通话 | `state / hangup_state / hangup_cause / linked_id(=uniqueid)` | `CallInfoDO.java:55,67,70,73` | 原生 `cdr.disposition+billsec` 回填 `hangup_state`（`CdrRecoveryService.java:203-207`） | **业务表无 disposition/billsec**，对外报表口径需明确取哪张表 |
| 工单 | `1 待派 / 2 处理中 / 3 已关闭` | `CallTicketService.java:52-54` | 派单 `:184-207`；派组回退待认领 `:233-235`；认领 `:248-258`；关闭 `:285-293`；SLA 超时扫描 `:402-412` | 优先级常量 `:57`；无「挂起/重开」态 |
| 通话轮次 | `seq` 自增 | `CallRealtimeTurnDO.java:44` | `RealtimeTurnRecorder` 落 `user_text/bot_text/interrupted` | 轮次与 CDR 的关联键无文档 |
| IVR 节点 | 16 类（start/参数字段/意图/条件/转接/…） | `UserIntent.java:133-613` | `NodeState.proceed` 单循环（`:43-69`），挂断退出（`:52`） | 分支连线靠 JSON `nextNode`；无画布、无 schema 导出 |
| 租户 | `enabled=0/1` + 授权码（账号额度;到期时间） | `CoreTenant.java:39-66`；`TenantConstant.java:41-64` | 停用→业务 403（`TenantScopeFilter.java:22-63`）；到期在登录时校验（`AuthController.java:95-110`） | 无套餐/并发/存储配额；到期是否中断进行中的通话未定义 |
| Webhook 事件 | 7 类 | `WebhookEventEnum.java:15-33` | 异步投递 + HmacSHA256；失败不自动重试 | 缺「外呼任务状态变更」「工单流转」「坐席状态变更」事件 → 外部系统无法感知 |

---

## 5. 需求缺口与待澄清问题（按优先级）

### P0 — 阻塞需求锁定 / 阻塞上线

| # | 缺口 / 问题 | 现状与证据 | 需要澄清或补齐 | 建议验收口径 |
|---|---|---|---|---|
| 1 | **需求与验收基线整体缺失** | `docs/**/*.md` 被 `.gitignore:146` 排除；19 篇被引文档（`00/02/08/16/17/18/19/21/31/38/39/40/41/42/46/54/55/58/64`）全部不在仓库；无 PRD | 是否将「接口清单 / 数据字典 / 状态机 / 验收总纲」纳入仓库并脱敏？由谁维护？ | 上述 4 份文档可被 `README` 链接且与代码一致（端点 523、表 91、状态机 7 组） |
| 2 | **真实外线未验收（呼入 + 外呼）** | `README.md:189,347-349` 自评 🟡/P0；证据均为 SIPp/模拟 | 目标运营商、中继协议（IP 对接 / 号码认证）、DID 段、呼叫并发与资费口径 | 真实号码按并发/时段/重呼拨出并回写；呼入振铃→排队→接听→挂断原因→CDR 全链可验 |
| 3 | **线路商默认 `mock` 静默降级** | `LineProviderRegistry.java:44-50`：`provider` 空即置 `mock` | 生产是否要求启动强校验/告警？mock 是否允许出现在生产？ | 生产 profile 下 `provider` 空或为 mock 时**启动失败或明确告警**；外呼任务列表可见当前线路商 |
| 4 | **号码「拨打中」永久占用并发** | `OutTaskCallMapper.java:122-130` 回收条件含 `call_time IS NOT NULL` | 回收阈值（现 60 分钟）与无 `call_time` 分支如何处理 | 构造「无 call_time 的 status=2」场景，超阈值后并发位可释放、记录标记 9999 |
| 5 | **账号配额校验为死代码** | `CoreUserServiceImpl.java:516-525` 判断位于抛异常之后 | 账号额度是否必须强校验？超限提示文案与错误码？ | 授权码额度=2 时建第 3 个用户必须失败并返回明确错误码（当前仅批量导入生效 `:344-350`） |
| 6 | **租户粒度不一致（提示词 / 知识库）** | `AiPromptDO.java:23` 无 `tenant_code`；`MaxKBProperty.java:7-25` 单 workspace | 提示词是否需租户级覆盖？知识库是否需按租户分库/分 workspace？ | 两个租户同名提示词互不影响；租户 A 检索不到租户 B 的知识库文档 |
| 7 | **README「跨租户写 401」与实现不符** | `TenantScopeFilter.java:22-63` 只对「租户不存在/停用」返回 **403**；跨租户读为「查不到」（`CallcenterTenantHandler.java:20-22,44-47`）；401 仅令牌层 | 对外契约到底以 401 还是 403 为准？是否需要统一的租户越权错误码？ | 明确一版错误码表并纳入接口清单；`verify-multitenant.ps1` 的 26 项断言与文档一致 |

### P1 — 影响可用性 / 商业化

| # | 缺口 / 问题 | 现状与证据 | 需要澄清或补齐 |
|---|---|---|---|
| 8 | 坐席端能力缺口 | 工作台无「接听/示忙」（`workbench/index.vue:370-375`）；H5 软电话无转接/保持/会议（`softphone.html:33-46`）；桌面 MicroSIP 物料缺失 | 是否提供独立坐席端（Web/桌面）？接听是否必须依赖话机？示忙入口归属工作台还是坐席管理？ |
| 9 | 实时性方案 | SSE + 8/10s 轮询（`callControl.ts:100-147`），无 WebSocket 业务通道；监控注释明示「不查 AMI、不推送」 | 实时监控/大屏的时延 SLA 是多少？是否需从 AMI 直推？ |
| 10 | SSE 鉴权头不一致 | `apis/seatAssistant.ts:82` 用 `xfjh ${token}`，其余用 `itxinfei-callcenter`（`utils/request.ts:78-79`，后端常量 `AppConstant.java:20`） | AI 实时助手面板是否实际可用？确认后统一前缀 |
| 11 | 按钮级权限在生产被关闭 | AOP `FunctionAuthAspect.java:46-90` 存在，但 `boot/.../application.yml:338-341` `enable-function: false` | 生产是否开启？前后端权限码清单由谁维护？ |
| 12 | 租户开通不初始化话务资源 | `TenantServiceImpl.java:151-216` 只建机构/角色/字典/管理员 | 新租户是否需要自动建队列/分机/默认路由/默认智能体？ |
| 13 | 无套餐 / 并发 / 存储配额 | `CoreTenant.java:39-66` 仅授权码额度 + 到期 | 商业化是否需要并发路数、AI 调用量、存储配额？如何计费与拦截？ |
| 14 | 计费/对账能力为空 | 全仓无账单、计费、结算模块 | 是否需要按租户话务量出账？与现有 `cdr` 的关系？ |
| 15 | Webhook 事件不全 + 不重试 | 仅 7 类事件（`WebhookEventEnum.java:15-33`）；`WebhookDispatcher.java:37` 需手工 retry | 是否补「任务/工单/坐席/租户」事件？重试策略（次数/退避）？ |
| 16 | 报表与 IVR 编排 | SLA/报表只读无目标配置；IVR 为列表表单非画布（`ivr/flow/index.vue:860-991`） | 「可视化编排」是否为必须交付项？SLA 目标（应答/放弃率）是否可配？ |
| 17 | 站内通知只读 | `calling/notify/index.vue:51,91,113` 无发送/模板 | 通知是否需要模板、批量发送、渠道（短信/邮件/企微）？ |

### P2 — 工程与文档治理

| # | 缺口 / 问题 | 现状与证据 | 需要澄清或补齐 |
|---|---|---|---|
| 18 | 文档口径系统性失真 | 模块数：README「17」(`README.md:46`)、CI 注释「12」(`ci.yml:12`)、实际 21 个 module 声明 / 22 个 pom；页面：「13 个真实页面」(`README.md:318`) 实际 45 页；路由：「110 条」实际前端 188 URL / 后端 523 端点；启动端口 README 写 9999（`:267`）实际 9010（`application.yml:3`）；`admin-web/README.md:75-77` 占位页清单已过期；`docs/README.md` 被白名单指向但不存在 | 建立单一数字真源（脚本生成）并纳入 CI 校验 |
| 19 | 建库与迁移不在仓库 | 全仓 0 个 `.sql`；无 Flyway/Liquibase | 是否提供脱敏 schema + 种子；迁移是否引入版本化工具 |
| 20 | `.env.example` 缺必需项 | 缺 `ITXINFEI_CALLCENTER_JWT_SECRET`（无默认值 `application.yml:160`）、`REDIS_PASSWORD`、`MAXKB_*`、`FILE_DES_KEY` | 补齐并标注「必填/可选」 |
| 21 | 前端无单测；E2E 跑 mock | 无 vitest；Playwright 3 spec 自陈 mock（`e2e/paths.spec.ts:5-9`） | 关键页（工作台/外呼/话单）是否需要真后端 E2E |
| 22 | 无开放平台 | 无 AppKey/签名/限流；4 个 `-api` 为内部 Feign（`UserClient.java:15`） | 是否对外开放 API？若要做，需 AppKey/签名/限流/审计四件套 |
| 23 | SSO / 微信登录缺失 | `OtherCodeTokenGranter.java:24,38` 抛「暂不支持」 | 目标客户是否要求企微/钉钉/SSO 登录 |
| 24 | MaxKB 部署口径 | `maxkb/Dockerfile:16` 产物名与 EXPOSE 9010 对不上实际 9011；workspace 硬编码 `default` | 统一文档 + 配置化 workspace |
| 25 | CHANGELOG 形同虚设 | 仅 1 条（`CHANGELOG.md:1`） | 是否要求随版本维护 |

---

## 6. 建议的下一步（需求侧，不改代码）

1. **先补「四件套」再谈开发**：接口清单（可用 `@Function` 注解自动汇总 523 条）、数据字典（从 91 个 `@Table` 反推后人工校对）、状态机（本文第 4 节可直接作为初稿）、验收总纲（把 13 个 `verify-*.ps1` + 26 项多租户断言改写成用例表）。
2. **锁定 3 个对外契约**：租户越权错误码（401 vs 403）、CDR 口径（`call_info` vs 原生 `cdr`）、Webhook 事件集与重试策略。
3. **P0 清单逐条开澄清单**：真实外线联调条件、线路商生产强校验、外呼并发位回收边界、租户开通初始化范围、提示词/知识库租户粒度。
4. **文档纠偏作为独立任务**：把 README 与 `admin-web/README.md` 的数字、端口、占位页清单改为脚本生成或直接删除不可核对的数字。
