# xfhj-call-server · 待并入 SmartCall 的服务端代码

这里放「心飞呼叫」新增的服务端代码，目录结构与 `smart-aster` 完全一致，**不是可独立编译的工程**，需要拷进底座后编译。

## 为什么放在补丁目录

- SmartCall 是第三方仓库（`gitee.com/gdzWork/SmartCall`），不在它的工作区里直接改，避免和上游混淆。
- 代码沿用它的技术约定：MyBatis-Flex + `JpowerBaseMapper` + `BaseServiceImpl` + `R`，拷进去即可编译。

## 并入步骤

1. 把 `smart-aster/src/main/java/...` 下的包整体拷到 SmartCall 的 `smart-aster/src/main/java/`，包名不变。
2. 新库先导入底座的 `smart-aster` / 主库 SQL（`mysql_smartaster.sql` 等），再在业务库执行 `sql/xfhj-db-call-center.sql` 建本项目新增表。
3. 直接编译：本批代码只用 Lambda 引用字段，没有依赖 MyBatis-Flex 生成的 `*TableDef`，不需要跑代码生成。
4. 启动 `smart-boot`，访问 `http://127.0.0.1:9999/seat/page`、`/skill/page`。

**注意命名冲突**：SmartCall 已有 `constants/QueueStrategyEnum`（Asterisk 队列策略，字符串枚举）。本补丁的策略枚举叫 `SkillStrategyEnum`（业务口径 0–4），通过 `asteriskStrategy()` 换算到已有的 `QueueStrategyEnum`。拷贝前先比对目标路径是否已存在同名文件，本补丁不应覆盖底座任何已有文件。

## 本批包含

| 文件 | 说明 |
| --- | --- |
| `constants/SeatStatusEnum`、`SeatTypeEnum` | 坐席状态、坐席类型 |
| `constants/SkillStrategyEnum`、`FullBusyTypeEnum`、`OverflowTypeEnum` | 技能组策略与全忙/溢出处理 |
| `constants/NumberTypeEnum`、`NumberPoolTypeEnum`、`VoicePurposeEnum`、`ScheduleTypeEnum`、`CallRouteDirectionEnum`、`CallRouteTargetEnum`、`TrunkTypeEnum`、`TrunkConnectTypeEnum` | 号码类型、号码池取号策略、语音用途、日程类型、路由方向与目标类型、中继用途与对接方式 |
| `dbs/entity/seat/CallSeatDO` | 坐席实体，继承 `TenantEntity`，自带租户与审计字段 |
| `dbs/entity/skill/CallSkillGroupDO`、`CallSeatSkillDO` | 技能组、坐席技能关系 |
| `dbs/entity/number/CallNumberDO`、`CallNumberPoolDO`、`CallNumberPoolRelDO`、`CallNumberPoolCursorDO` | 号码、号码池、池-号码关系、取号游标 |
| `dbs/entity/media/CallVoiceFileDO` | 语音文件元数据（名称、fileId、时长、格式、用途） |
| `dbs/entity/schedule/CallScheduleDO` | 日程（日期区间、每日时段、周几、优先级） |
| `dbs/entity/route/CallRouteDO` | 号码路由（正则号码、方向、优先级、日程、目标类型与目标值） |
| `dbs/entity/trunk/CallTrunkDO` | 线路中继（用途、对接方式、对端地址、认证、线路号码、外呼参数） |
| `dbs/dao/seat/mapper/CallSeatMapper`、`dbs/dao/skill/mapper/*`、`dbs/dao/number/mapper/*` | 继承 `JpowerBaseMapper` |
| `dbs/dao/seat/CallSeatDao` | 坐席分页与工号查重 |
| `dbs/dao/skill/CallSkillGroupDao`、`CallSeatSkillDao` | 技能组分页、名称查重、成员关系维护 |
| `dbs/dao/number/CallNumberDao`、`CallNumberPoolDao`、`CallNumberPoolRelDao`、`CallNumberPoolCursorDao` | 号码/池分页、唯一性校验、池成员与游标维护 |
| `dbs/dao/media/CallVoiceFileDao` | 语音文件分页、名称查重、按用途取启用列表 |
| `dbs/dao/schedule/CallScheduleDao` | 日程分页、名称查重、启用列表（按优先级倒序） |
| `dbs/dao/route/CallRouteDao` | 路由分页、名称查重、按方向取启用路由（优先级倒序） |
| `dbs/dao/trunk/CallTrunkDao`、`mapper/CallTrunkMapper` | 中继分页、名称/对端地址/认证账号查重、启用列表、全字段更新（支持清空可空字段） |
| `pojo/vo/seat/SeatQueryVO` | 坐席查询条件 |
| `pojo/vo/skill/*` | 技能组查询、坐席分配入参、成员出参 |
| `pojo/vo/number/*` | 号码/池查询、号码分配入参、池成员出参 |
| `pojo/vo/media/VoiceFileQueryVO` | 语音文件查询条件 |
| `pojo/vo/schedule/ScheduleQueryVO` | 日程查询条件 |
| `pojo/vo/route/RouteQueryVO` | 路由查询条件 |
| `pojo/vo/trunk/TrunkQueryVO` | 中继查询条件 |
| `pojo/vo/cdr/CdrQueryVO`、`CdrDetailVO`、`CdrStatsVO`、`CdrRecordingVO` | 通话记录查询、详情、统计、录音标识 |
| `pojo/vo/agent/AgentQueryVO`、`AgentDetailVO`、`AgentModelOptionVO`、`AgentVoiceOptionVO` | 智能体查询、详情（含技能与知识库）、模型与音色下拉 |
| `dbs/dao/agent/mapper/AgentAdminMapper` | 智能体全字段更新，支持可选项清空与 JSON 列写入 |
| `dbs/dao/outbound/mapper/OutboundTaskAdminMapper`、`OutboundStatsMapper` | 外呼任务全字段更新（可清空周末/重呼/开始日期）、按任务聚合号码量 |
| `pojo/vo/outbound/*` | 外呼任务查询、分页、保存、统计、号码查询与导入、模板/线路下拉、任务计数 |
| `service/IOutboundTaskService`、`impl/OutboundTaskServiceImpl` | 外呼任务增删改查、启停结束、号码池导入/删除/分页、进度统计、模板与线路校验 |
| `service/support/OutboundScheduleMatcher` | 外呼时间窗判断：星期、工作日/周末独立时段、开始日期、手动启动覆盖 |
| `service/support/OutboundTaskScheduler` | 外呼调度：定时拉起、Redis 锁与节奏、并发空位、取号占号、AMI Originate、无剩余工作时自动结束 |
| `listener/OutboundTaskCallListener` | AMI 事件回写：Originate 成功/失败、挂机结果、`linkedId` 配对 |
| `dbs/dao/ivr/OutTaskDao`、`OutTaskCallDao` | 定时候选、原子启动、取号、占号、并发计数、剩余工作量判断 |
| `dbs/dao/ivr/mapper/OutTaskMapper`、`OutTaskCallMapper` | 显式 SQL：标记启动、占号/回滚/完成、按 `linkedId` 查号、自动结束 |
| `dbs/dao/cdr/CdrDao`、`mapper/CdrStatsMapper` | 通话分页、对话/转接查询、按天聚合统计（显式带租户） |
| `service/ICallSeatService`、`impl/CallSeatServiceImpl` | 坐席增删改查、状态切换、分机绑定与下发、密码重置 |
| `service/ICallSkillGroupService`、`impl/CallSkillGroupServiceImpl` | 技能组增删改查、启停、成员分配、队列与成员同步 |
| `service/ICallRouteService`、`impl/CallRouteServiceImpl` | 路由增删改查、启停、正则与引用校验、按号码匹配 |
| `service/ICallTrunkService`、`impl/CallTrunkServiceImpl` | 中继增删改查、启停、IP/账号规则校验、端点下发与重推 |
| `service/ICallCdrService`、`impl/CallCdrServiceImpl` | 通话记录只读查询、详情、对话、转接、录音标识、按天统计 |
| `service/ICallAgentService`、`impl/CallAgentServiceImpl` | 智能体增删改查、启停、模型/音色下拉、运行期参数校验 |
| `service/support/ExtensionProvisioner` | 分机开通/回收：写 `ps_aors`、`ps_auths`、`ps_endpoints` |
| `service/support/TrunkProvisioner` | 中继下发/回收：写 `ps_endpoints`、`ps_aors`、`ps_auths`、`ps_endpoint_id_ips` |
| `service/support/QueueProvisioner` | 队列与成员同步：写 `queues`、`queue_members`，可选 AMI reload |
| `service/support/ScheduleMatcher` | 日程命中判断：日期区间、ISO 周几、每日时段 |
| `service/ICallNumberService`、`impl/CallNumberServiceImpl` | 号码增删改查、启停，删除时清理池内关系 |
| `service/ICallNumberPoolService`、`impl/CallNumberPoolServiceImpl` | 号码池增删改查、启停、号码覆盖式分配 |
| `service/ICallVoiceFileService`、`impl/CallVoiceFileServiceImpl` | 语音文件增删改查、启停、格式与时长校验 |
| `service/ICallScheduleService`、`impl/CallScheduleServiceImpl` | 日程增删改查、启停、日期/时段/周期校验 |
| `controller/SeatController` | `/seat` 下 9 个接口 |
| `controller/SkillGroupController` | `/skill` 下 11 个接口（含重推队列） |
| `controller/NumberController`、`NumberPoolController` | `/number` 6 个、`/number-pool` 10 个接口 |
| `controller/VoiceFileController` | `/voice` 下 7 个接口 |
| `controller/ScheduleController` | `/schedule` 下 7 个接口 |
| `controller/RouteController` | `/route` 下 7 个接口（含匹配试算） |
| `controller/TrunkController` | `/trunk` 下 8 个接口（含重推） |
| `controller/CdrController` | `/cdr` 下 6 个接口（分页、统计、详情、对话、转接、录音） |
| `controller/AgentController` | `/agent` 下 8 个接口（分页、模型、音色、详情、增改删、启停） |
| `controller/OutboundTaskController` | `/outbound` 下 14 个接口（分页、模板/线路下拉、详情、增改删、启停结束、统计、号码分页/导入/删除） |

接口：

- 坐席：`GET /seat/page`、`GET /seat/{id}`、`POST /seat`、`PUT /seat`、`DELETE /seat/{id}`、`POST /seat/{id}/status`、`POST /seat/{id}/bind-extension`、`GET /seat/{id}/extension`、`POST /seat/{id}/reset-password`。
- 技能组：`GET /skill/page`、`GET /skill/list`、`GET /skill/{id}`、`POST /skill`、`PUT /skill`、`DELETE /skill/{id}`、`POST /skill/{id}/enabled`、`GET /skill/{id}/seats`、`POST /skill/{id}/seats`、`DELETE /skill/{id}/seats/{seatId}`、`POST /skill/{id}/sync`。
- 号码：`GET /number/page`、`GET /number/{id}`、`POST /number`、`PUT /number`、`DELETE /number/{id}`、`POST /number/{id}/enabled`。
- 号码池：`GET /number-pool/page`、`GET /number-pool/list`、`GET /number-pool/{id}`、`POST /number-pool`、`PUT /number-pool`、`DELETE /number-pool/{id}`、`POST /number-pool/{id}/enabled`、`GET /number-pool/{id}/numbers`、`POST /number-pool/{id}/numbers`、`DELETE /number-pool/{id}/numbers/{numberId}`、`GET /number-pool/{id}/next`。
- 语音文件：`GET /voice/page`、`GET /voice/list`（可按 `purpose` 过滤）、`GET /voice/{id}`、`POST /voice`、`PUT /voice`、`DELETE /voice/{id}`、`POST /voice/{id}/enabled`。
- 日程：`GET /schedule/page`、`GET /schedule/list`、`GET /schedule/{id}`、`POST /schedule`、`PUT /schedule`、`DELETE /schedule/{id}`、`POST /schedule/{id}/enabled`。
- 路由：`GET /route/page`、`GET /route/{id}`、`POST /route`、`PUT /route`、`DELETE /route/{id}`、`POST /route/{id}/enabled`、`GET /route/match`。
- 中继：`GET /trunk/page`、`GET /trunk/list`、`GET /trunk/{id}`、`POST /trunk`、`PUT /trunk`、`DELETE /trunk/{id}`、`POST /trunk/{id}/enabled`、`POST /trunk/{id}/sync`。
- 通话记录：`GET /cdr/page`、`GET /cdr/stats`、`GET /cdr/{id}`、`GET /cdr/{id}/messages`、`GET /cdr/{id}/transfers`、`GET /cdr/{id}/recording`。
- 智能体：`GET /agent/page`、`GET /agent/model/list`、`GET /agent/voice/list`、`GET /agent/{id}`、`POST /agent`、`PUT /agent`、`DELETE /agent/{id}`、`POST /agent/{id}/status`。
- 外呼任务：`GET /outbound/page`、`GET /outbound/route/list`、`GET /outbound/trunk/list`、`GET /outbound/{id}`、`POST /outbound`、`PUT /outbound`、`DELETE /outbound/{id}`、`POST /outbound/{id}/start`、`/pause`、`/finish`、`GET /outbound/{id}/stats`、`GET /outbound/{id}/phones`、`POST /outbound/{id}/phones`、`DELETE /outbound/{id}/phones/{phoneId}`。

## 编译与联调验证

已实测：把本目录拷入 `D:\MyCode\SmartCall` 的 `smart-aster`，执行：

```powershell
mvn -B -o -pl smart-boot -am -DskipTests package
```

`BUILD SUCCESS`，生成 `smart-boot-exec.jar`，`javac [release 25]`，最近一次 2026-11-22 22:53。

应用已在真实 MySQL 8.0、Redis 3.0.504 上启动，AMI 使用本地仿真器完成登录（识别为 Asterisk 22）。通过管理端 API 创建仿真中继、外呼任务、导入 2 个号码并启动，调度器真实下发 2 次 Originate，AMI 回写 `linked_id`、`count=1`、`call_result=1000`，Redis `call:variable:<paramsId>` 正常生成。**这不是运营商真实外线结果**，真实 Asterisk/PJSIP、SIP 注册、媒体质量仍未验证。调度行为也已真实验收：`robot_num=2` 两个 Originate 间隔 22 ms；`rest_seconds=6` 两次下发间隔约 10.1 秒；时间窗外 12 秒 0 次下发；单号码拨完自动结束；存在待重呼号码时不会被误结束。定时任务状态机：启动 `status=1/autoStarted=true`，结束 `status=2`，重新导入号码后 `status=0/autoStarted=false`。

`OutboundScheduleMatcher` 另跑了 20 条独立断言（工作日/周末独立时段、边界时间、定时候选、手动启动覆盖开始日期、跨天非法窗口、空窗口、空星期、无前导零时间），全部通过。断言脚本在临时工作区，不随仓库提交。

联调中修掉的问题：

- `dbs.dao.route.CallRouteDao` 与底座 `dbs.dao.ivr.CallRouteDao` 同名 Bean，路由侧改为 `@Repository("routeCallRouteDao")`；
- 两个 `CallRouteMapper` 接口同名，路由侧改名 `RouteMapper`，DAO 与服务泛型同步；
- `ps_aors.remove_existing` 是 Asterisk 枚举列，`AorsDO` 改为 `String`，线路下发写 `yes/no`；
- 前端业务前缀 `/smart-aster`、认证前缀 `/smart-auth`、客户端头 `jpower-auth`、Token 头 `Authorization: jpower ...` 全部按真实协议修正，`npm run build` 与代理请求通过。

取号游标的 CAS 语句在真实 MySQL 8.0 上做过并发压测：8 线程 × 25 次，200 次取号无重复，5 个号码各 40 次，详见 `docs/03-技术栈基线.md`。但整条接口链路没有起应用跑过，租户列填充、MyBatis-Flex 更新拦截器在真实请求下的行为仍未验证。

## 本轮质量修复（2026-11-22）

- 号码分配：`numberId` 判空、同一请求内去重、号码必须存在、`weight` 限定 1–100；权重为 0 会让加权随机退化成「只取第一个」。
- 坐席分配：`seatId` 判空、去重、坐席必须存在、`level` 限定 1–100（1 最高，对应 Asterisk 队列 penalty）。
- 取号接口：`type` 只接受 1/2，非法值不再被静默当作主叫显号。
- 坐席：分机号去空格并做全局唯一校验（`ps_endpoints.id` 不能重复）；最大并发限定 1–10；编辑时分机留空表示「不修改」，不静默解绑。
- 号码：手机号/号码先去空格再查重，避免 `" 010 "` 和 `"010"` 同时入库。
- 前端：拦截器统一抛 `ApiError`（不再 reject 裸对象）；三个页面共用 `getErrorMessage`；号码权重与坐席等级改为可编辑并在保存时保留原值；启用号码/坐席下拉改成分页拉全量；启停接口校验返回的 `boolean`。
- 语音文件：名称去空格并查重；`fileId` 必须为正数；格式只在 wav/mp3/gsm/sln 白名单内并转小写；时长上限 1 小时（毫秒）；用途只接受 0–3。前端新增「语音文件」菜单页，支持按用途/启用状态筛选。
- 日程：名称查重；优先级 0–10；周几只接受 1–7 且去重后按序落库；日期严格 `yyyy-MM-dd`；时间接受 `HH:mm`/`HH:mm:ss` 并统一成 `HH:mm:ss`；结束时间必须晚于开始时间，不支持跨天（跨天拆两条）。指定时间类型强制要求起止日期。前端新增「日程管理」页。
- 中继：名称查重；IP 对接只接受 IPv4/CIDR 且地址唯一，需要外呼时禁用 CIDR；账号认证账号唯一、密码 4–80 位；被路由引用的中继禁止删除；自定义全字段更新，切换对接方式时能真正清空旧认证信息与线路号码，避免 `updateById` 忽略 null 留下脏数据。
- 路由目标：外呼中继改为校验 `trunk_<ID>` 存在、支持外呼且未停用；前端路由页改成中继下拉，方向不匹配时直接拦下。
- 通话记录：只读，不提供改删；时间支持日期/分钟/秒三种写法，结束必须晚于开始；类型、呼出类型、状态、挂断状态全部枚举白名单校验；统计在数据库侧聚合，显式带 `delete_time = 0` 与当前租户，避免跨租户串数据。
- AI 智能体：模型必须存在且厂商与模型一致；名称、描述、音色、开场语、提示词按列长度校验；VAD/断句/静默引导区间校验，静默挂机次数依赖静默引导；`modelParams` 只接受 JSON 对象；编辑走专用全字段 SQL，真正支持清空可选项，`model_params` 用 `CAST(... AS JSON)` 写入；删除时级联软删技能与知识库。
- 外呼任务：模板只认 `ivr_call_route.process=2` 且启用；线路只认本项目 `trunk_<id>`，中继需启用且支持呼出；时间段、周几、重呼、并发、间隔、优先级全部服务端复校；编辑走全字段 SQL，开始日期、周末时段、重呼配置都能清空；关闭自动去重时保留同批重复号码；进行中禁止编辑/删除/导入；结束只允许进行中任务；已结束任务导入新号码会回到未开始并重置 `auto_started`，定时任务可在下一个时间窗再次自动拉起；导入 0 个号码不会误改任务状态。

## 未完成、需要下一步补

- **中继校验**：取号只挑池内启用的主叫显号，不校验该号码在对应中继上是否可用。
- **路由目标**：坐席/技能组/放音/外呼中继已校验对象存在，SIP 地址与 IVR 编码仍是自由文本，等对应模块落地后补强。
- **中继在线状态**：注册/在线状态需要 AMI 查询，当前只能看本地配置与端点是否下发成功。
- **传输依赖**：UDP/TCP/TLS 只是写入端点，`transport-*` 必须已在 Asterisk 配置好，否则端点无法注册/呼叫。
- **路由执行**：`GET /route/match` 只回答「命中哪条」，真正把通话送去坐席/队列/放音/中继需要在 AGI 侧接上路由解析，尚未接。
- **通话记录联调**：分页、详情与按天聚合统计都还没起应用跑过；`call_info` 系列表来自底座 `mysql_smartaster.sql`，新库要先导入底座 SQL，再导入本项目的 `xfhj-db-call-center.sql` 建新增业务表。
- **录音播放**：只返回录音标识；数字 ID 依赖资源服务 `/file/url/{id}`，微服务模式下要确认网关是否把该路径路由到资源服务。
- **通话记录导出**：批量导出 Excel、按坐席/队列维度的报表都没做。
- **跨库一致性**：分机、队列、中继写的是 Asterisk realtime 库，业务库写失败时靠补偿删除收敛，没有 XA；失败路径未实测。
- **取号接口联调**：CAS 只在 SQL 层压测过，起应用后还要确认租户列自动填充、唯一键冲突重试在真实请求里按预期工作。
- **实时状态**：坐席状态目前靠手动接口改，真实状态（签入/通话/小休）需要从 AMI 事件或队列事件回写，并推给前端（SSE/WebSocket）。
- **权限码**：还没加 `@Function` / `@Menu` 注解，菜单与按钮权限待与 `tb_core_function` 对齐。
- **语音文件只在库里有元数据**：没有上传接口，音频本体仍走 SmartCall 已有的文件服务，`fileId` 指过去。前端也不做试听，因为拿不到稳定播放地址。等文件服务 API 确认后再补上传与试听。
- **智能体仅完成基础管理**：技能、知识库、模型、音色、用户画像与变量都还没有管理接口；详情抽屉只读展示技能与知识库，复杂 JSON 表单一律未做。智能体分页、增改与状态切换尚未起应用做过真实请求验证。
- **占用回收已实现、未实测**：`status=2` 且 `call_time` 超过 `stale-minutes`（默认 60 分钟）的记录会置为已拨打、结果 9999 异常，释放并发位；阈值是否误伤长通话未验证。
- **真实 PBX 未联调**：仿真 AMI 已跑通 Originate 与回写；真实 Asterisk/PJSIP、SIP 注册、运营商外线、`call.agi?type=2` 消费 Redis 参数仍未验证。
- **`auto_started` 需执行增量 SQL**：`sql/xfhj-db-outbound-scheduler.sql` 只执行一次，含 `auto_started` 列与调度查询索引；不执行会导致定时候选查询报列不存在，号码量大时查询也会退化成全表扫描。当前已在真实库执行并确认 4 个索引存在。
- **暂停后不自动恢复**：暂停后 `auto_started` 仍为 1，下一个时间窗不会自动恢复，这是为了避免用户主动暂停的任务被定时器重新拉起；是否需要“恢复后继续定时”产品口径未确认。已结束任务重新导入号码时会重置 `auto_started`，可再次参与定时启动。
- **任务自动结束已实现**：调度器每轮检查，没有待拨、拨打中、待重呼号码时把进行中任务置为已结束，默认 `xfhj.outbound.auto-finish=true`；AMI 事件丢失导致号码停在拨打中时，仍需等 stale 回收后才会结束。
- **配置未写入 `application.yml`**：`xfhj.outbound.enabled/fixed-delay-ms/initial-delay-ms/auto-finish` 当前靠代码默认值，部署时可按需覆盖。
