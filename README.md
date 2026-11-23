# 心飞呼叫 · xfhj

> 一套以 Asterisk + Spring Boot 为内核、带 Vue 管理端的 AI 呼叫中心工程。
>
> 不是把两个开源项目做代码级拼接，而是把「AI 语音内核」和「运营管理台」合成一套可继续演进的业务系统。

## 这是什么

心飞呼叫的语音内核源自 [SmartCall](https://gitee.com/gdzWork/SmartCall)：它已经打通 Asterisk 的 AGI、AudioSocket、AMI，具备 AI 实时语音、通话记录、IVR 流程等能力，但**没有业务管理端**。完整后端源码已经并入本仓库根目录，不再依赖外部工程。

运营模型参考 [openCallHub](https://gitee.com/itxinfei/openCallHub-master)：它有坐席、技能组、号码池、路由、线路中继和 Vue 前端，但语音内核是 FreeSWITCH 路线，AI 能力不是它的强项。

本项目做的是**业务需求层面的合并**：

- 以 SmartCall 为内核底座，保留其 Asterisk 全链路与 AI 语音能力；
- 以 openCallHub 的管理模型和前端交互为参考，重建一套 Vue 3 管理端；
- 后端按 Maven 多模块工程完整收进仓库根目录，业务代码与内核模块同仓编译；
- 新表、新接口、新页面统一按 `xfhj` 规范命名，文档先行，代码可回退。

当前状态一句话：**管理端与后端已整合为单一工程，可编译、可构建、可启动；MySQL/Redis 已真实导入并联调，外呼调度器用仿真 AMI 跑通 Originate 与结果回写；真实 Asterisk/PJSIP/运营商外线、实时状态与完整验收还没做完，不是可直接上线的成品。**

## 为什么不是直接用一个现成项目

| 维度 | SmartCall | openCallHub | 心飞呼叫 |
| --- | --- | --- | --- |
| 语音内核 | Asterisk AGI / AudioSocket / AMI，链路完整 | FreeSWITCH 为主 | 继承 SmartCall，不重写内核 |
| AI 能力 | 模型、音色、实时语音、通话记录 | 偏传统呼叫中心 | 保留内核，并补智能体管理端 |
| 管理端 | 没有 | Vue 前后端，业务模型完整 | 用 Vue 3.5 + Vite 8 重建，按本项目业务重写 |
| 技术栈 | Spring Boot + jpower，版本偏旧 | 版本较旧 | JDK 25 + Spring Boot 3.5.16 + MyBatis-Flex 1.11.8 |
| 二次开发 | 直接改上游仓库，容易混 | 同左 | 后端与前端同仓，一次构建、一个发布包 |

直接拿 SmartCall，要自己从零补一套运营后台；直接拿 openCallHub，要换掉 FreeSWITCH 内核才能接 AI 实时语音。两条路都得重做一半，所以选择“内核 + 管理端”分层的做法。

## 架构

```text
浏览器
  │  /api
  ▼
xfhj-admin-web              Vue 3.5.46 / Vite 8.3.8 / ant-design-vue 4
  │
  ▼
xfhj-boot :9999                Spring Boot 3.5.16 / JDK 25 / jpower 3.0.7
  ├─ xfhj-aster            Asterisk 内核与呼叫中心业务：AGI / AudioSocket / AMI / CDR
  ├─ MySQL 8.0              业务表、CDR、Asterisk realtime
  └─ Redis 7.4              会话、缓存、坐席状态
             ▲
             │ SIP 5060 / AMI 5038 / AGI 4573 / AudioSocket 8091
             ▼
Asterisk 22 LTS             分机、队列、中继、录音、媒体流
```

分层原则：

- **内核只管通话**：Asterisk 负责信令、媒体、队列、录音；xfhj-aster 负责 AGI、AudioSocket、AMI 与 AI 会话。
- **管理端只管运营**：坐席、技能组、号码池、路由、中继、外呼任务、通话记录、智能体配置。
- **业务表与实时配置分离**：`call_*` 存业务口径，`ps_*`、`queues`、`queue_members` 由服务端下发到 Asterisk realtime，避免两套数据各说各话。

## 能力现状

截至 2026-11-23，后端共 **15 个 Controller、110 个路由映射**；前端 **13 个真实页面、8 个占位页、100 个业务接口调用（含 auth 共 103）**。共 **13 张 `call_*` 业务表**（不含底座已有表），其中 `call_did` 是 B4 新增的 DID 归属权威表，`call_platform_audit` 是 B5 新增的平台操作审计表。接口路径已逐条对齐，未发现前端调用不存在的后端路径；页面级闭环、完成度与开源竞品需求补齐见 [`docs/10-管理端对接与完成度评估.md`](docs/10-管理端对接与完成度评估.md)。

| 模块 | 状态 | 能做什么 | 还差什么 |
| --- | --- | --- | --- |
| 人工坐席 | 已落地 | 工号/分机/技能/状态，分机自动写入 PJSIP realtime，支持改绑、重置密码、回收 | 真实在线状态未接 AMI |
| 技能组与队列 | 已落地 | 策略、超时、排队长度、坐席分配；逻辑队列名租户内唯一，非默认租户物理队列自动加 `t{tenantCode}_`，成员用物理端点写入 `queues` / `queue_members` | 真实 `Queue()` 排队、全忙/溢出、排队音未验收；队列运维接口只保留了规划 |
| 号码与号码池 | 已落地 | 主叫/被叫号码、随机/轮询池、覆盖式分配、测试取号 | 不校验号码在中继上的可用性 |
| 线路与中继 | 已落地 | IP/账号对接、端点下发与重推、外呼端点 `trunk_<ID>` | 注册/在线状态待 AMI 查询 |
| 号码路由 | 已落地 | 正则号码、方向、优先级、日程、坐席/队列/放音/中继目标、匹配试算 | Gate 1 已按 `call_route` 分派坐席/技能组/SIP/IVR；真实 PBX 振铃、放音目标未验收 |
| 通话记录 | 已落地 | 分页、详情、对话、转接链、录音标识、按天统计 | 无导出、无坐席/队列维度报表 |
| AI 智能体 | 基础管理已落地 | 模型、音色、开场语、提示词、VAD/静默参数、启停、详情只读技能与知识库 | 技能、知识库、模型、音色、画像、变量管理未做 |
| 语音文件 | 已落地 | 元数据登记、用途、格式与时长校验、启停 | 上传与在线试听未接文件服务 |
| 日程 | 已落地 | 日期区间、每日时段、周几、优先级，供路由引用 | 节假日、跨天拆分未做 |
| 外呼任务 | 管理端与调度器已落地 | 任务配置、号码池、导入/去重、启停结束、进度统计、模板/线路校验；调度器按并发/间隔/时间窗取号并下发 Originate，AMI 事件回写结果，超时占用自动回收，无剩余号码时自动结束 | **仿真 AMI 已联调；真实 Asterisk/PJSIP/外线、回收阈值未验证** |
| 多租户与平台运营 | B1–B7 已落地 | 业务表按 `tenant_code` 隔离；中继/DID/路由/队列/分机带租户命名空间；业务接口只认令牌租户，跨租户写 401；平台可查租户、启停、改配额、进入作用域、查看审计；停用租户业务 403 | 租户创建/删除仍走底座；停用租户仍可登录；平台权限只认 root；真实 PBX 未验 |
| 坐席工作台/软电话 | 未开始 | — | 签入/签出、示忙/示闲、接听/挂断、保持/转接/会议、来电弹屏、WebRTC；当前前端无任何软电话依赖 |
| 实时监控/主管看板 | 未开始 | — | 坐席/队列/中继实时状态、监听/耳语/强插、排队与服务水平 |
| 系统与权限 | 底座已有，前端未接 | 底座 `tb_core_*` 用户/角色/菜单/组织/日志 | 前端 5 个系统页仍是占位，菜单静态、按钮权限未接 |
| 统计报表 | 未开始 | — | 呼叫趋势、AI/人工占比、坐席效能、外呼达成 |
| IVR 可视化编排 | 未开始 | 底座已有 `ivr_call_route.flow` JSON 与流程 CRUD | 节点编辑器、schema 导出 |

> 完整的接口字段、校验口径和未完成项见 [`docs/02-管理端接口清单.md`](docs/02-管理端接口清单.md)；整体阶段、模块状态、运行环境与未完成项见 [`docs/07-项目进度台账.md`](docs/07-项目进度台账.md)；逐功能测试步骤、验收标准与优化清单见 [`docs/08-待办功能与测试清单.md`](docs/08-待办功能与测试清单.md)。

## 技术栈

### 服务端

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 25.0.3 | 编译目标 `release 25` |
| Spring Boot | 3.5.16 | 3.5 线最新补丁，官方兼容 Java 25 |
| Spring Framework | 6.2.19 | 由 Boot 解析 |
| MyBatis-Flex | 1.11.8 | 六个构件显式锁版本，避免被 jpower BOM 拉回 1.11.5 |
| jpower | 3.0.7 | 登录、租户、菜单、权限码底座，不动 |
| Maven | 3.9.16 | 本地仓库独立，避免污染默认 `~/.m2` |
| MySQL | 8.0.36+ / 8.4 LTS | 驱动 9.7.0 只支持 8.0+ |
| Redis | 7.2+ / 7.4 | 3.x 仅功能可用，生产必须升级 |
| Asterisk | 22 LTS | 需要 `res_pjsip`、`app_queue`、AMI、AGI、AudioSocket |

### 管理端

| 组件 | 版本 |
| --- | --- |
| Node.js | >= 22.12.0（实测 22.23.2） |
| Vue | 3.5.46 |
| Vite | 8.3.8（Rolldown 内核） |
| TypeScript | 5.9.3 |
| ant-design-vue | 4.2.6 |
| Pinia / vue-router | 2.3.1 / 4.6.5 |
| axios / dayjs / Less | 1.21.1 / 1.11.23 / 4.9.1 |

版本选择依据、升级踩坑与回退方式见 [`docs/03-技术栈基线.md`](docs/03-技术栈基线.md)；中间件端口、库名与验收清单见 [`docs/04-中间件版本要求.md`](docs/04-中间件版本要求.md)。

## 目录

```text
xfhj
├── pom.xml                        # 后端父 POM
├── xfhj-boot/                     # 启动模块，产出 xfhj-boot-exec.jar
├── xfhj-aster/                    # Asterisk 内核与呼叫中心业务
├── xfhj-auth/                     # 登录与令牌
├── xfhj-upms/                     # 用户、角色、菜单、租户
├── xfhj-gateway/                  # 网关
├── xfhj-common/                   # 公共组件
├── xfhj-api/                      # 服务间接口
├── xfhj-ops/                      # 运维模块
├── xfhj-maxkb/                    # 知识库集成
├── sql/                           # 本项目业务表与增量迁移
│   ├── base/                      # 底座建库脚本
│   └── xfhj-db-*.sql              # 呼叫中心业务迁移
├── scripts/                       # 构建、验收脚本与部署资产
│   └── deploy/                    # 单机/容器部署资产
│       ├── boot/                  # 单体后端 docker-compose
│       └── asterisk/              # Asterisk 镜像、配置与 compose
├── docs/                          # 需求、规范、接口与验收文档
├── xfhj-admin-web/                # Vue 管理端
│   ├── src/apis/                  # 按模块封装的接口
│   ├── src/views/calling/         # 坐席、技能、号码、语音、日程、路由、中继、CDR、外呼
│   ├── src/views/ivr/agent/       # AI 智能体
│   └── README.md
├── release/                       # 构建产物与部署包，不入库
└── README.md
```

命名规则：本项目必需的文件和目录以 `xfhj-` 开头，名字要见名知意；`docs`、`sql` 这类通用目录不加前缀。详见 [`docs/00-命名规范.md`](docs/00-命名规范.md)。

## 快速开始

### 0. 前置

- JDK 25、Maven 3.9.x、Node 22.12+
- MySQL 8.0+、Redis 7.x、Asterisk 22（完整联调才需要 Asterisk）
- 后端源码就在当前仓库根目录，不需要再克隆 SmartCall

### 1. 建库

先导入底座脚本，再导入本项目脚本：

```powershell
# 顺序不能反：call_info、ivr_call_route 等底座表要先存在
cmd /c "mysql -uroot -p smartaster < D:\MyCode\xfhj\sql\base\mysql_create_core.sql"
cmd /c "mysql -uroot -p smartaster < D:\MyCode\xfhj\sql\base\mysql_smartaster.sql"
cmd /c "mysql -uroot -p smartaster_asterisk < D:\MyCode\xfhj\sql\base\mysql_asterisk.sql"
cmd /c "mysql -uroot -p smartaster < D:\MyCode\xfhj\sql\xfhj-db-call-center.sql"
# 只需执行一次：增加 auto_started 列与调度查询索引
cmd /c "mysql -uroot -p smartaster < D:\MyCode\xfhj\sql\xfhj-db-outbound-scheduler.sql"
```

本项目新增表默认落在主库 `smartaster`，单独建库需要另配数据源。`xfhj-db-outbound-scheduler.sql` 是增量变更，不要重复执行。

### 2. 编译后端

```powershell
cd D:\MyCode\xfhj

# 检查 JDK、Maven、后端模块、关键类和端口
.\scripts\check-env.ps1

# 编译 xfhj-boot，产出可执行 JAR
mvn -B -o -pl xfhj-boot -am -DskipTests package
```

后端是完整的 Maven 多模块工程，直接在当前仓库编译，不再有“补丁同步”步骤。

### 3. 启动后端

确认 `xfhj-boot` 的 MySQL、Redis 配置后再启动。完整配置项、Asterisk 端口与排障对照见 [`docs/04-中间件版本要求.md`](docs/04-中间件版本要求.md)。

```powershell
cd D:\MyCode\xfhj
java -jar .\xfhj-boot\target\xfhj-boot-exec.jar
# 默认 http://127.0.0.1:9999
```

### 4. 启动管理端

```powershell
cd D:\MyCode\xfhj\xfhj-admin-web
npm ci
npm run dev
# http://localhost:3008，/api 代理到 127.0.0.1:9999
```

走微服务网关时，把代理目标改成网关地址：

```powershell
$env:VITE_PROXY_TARGET = "http://127.0.0.1:9000"
npm run dev
```

### 5. 构建与打包

```powershell
cd D:\MyCode\xfhj

# 后端 + 前端；产物不存在会直接失败
.\scripts\build.ps1

# 只构建后端
.\scripts\build.ps1 -SkipFrontend

# 生成可部署压缩包到 release/
.\scripts\package.ps1
```

`build.ps1` 固定 JDK 25 与 Maven 3.9.16，直接编译根目录 Maven 工程。前端 `npm run build` 会先跑 `vue-tsc --noEmit`，类型不过不会产出 `dist`。

## 业务约定

- **坐席与智能体是两回事**：`call_seat` 是人工坐席，`call_agent` 是 AI 智能体，接口与页面分开。
- **号码路由与 IVR 流程路由是两层**：`call_route` 决定“号码进哪条业务线”，`ivr_call_route` 决定“进线后走哪张流程图”。
- **外呼线路统一用 `trunk_<中继ID>`**：拨号串为 `PJSIP/<被叫>@trunk_<ID>`，与底座 `OutAgiHandler` 一致。底座种子数据里的 `99999999`、`88888888` 是旧标识，不能直接用于新任务。
- **DID 归属只认 `call_did`**：`phone` 全局唯一，DID 绑定租户、入站中继和可选呼入路由；`call_number` 只做外呼显号/号码池，不再承担入站归属。
- **入站租户在录音前判定**：`XFHJ_TENANT` → 中继端点 `tenantid` → `call_did`，冲突拒绝；默认租户无 DID 保留 `call_route` 兼容，非默认租户无 DID 直接挂断。
- **可清空字段走全字段 SQL**：`updateById` 会忽略 null，编辑开场语、周末时段、重呼配置这类可选项时必须用专用 Mapper，否则旧值清不掉。
- **演示数据不要直接上线**：底座 SQL 带有示例任务、示例技能组，导入后先清理或按业务重建。

## 开发约定

- **后端目录完整纳入仓库根目录**：根 `pom.xml` 直接聚合 `xfhj-*` 模块，不再走补丁覆盖，也没有二级后端目录。
- **大改动分批**：每批控制在 10–15 个文件，先编译/构建，再提交；提交信息用中文 `type: 简述`。
- **测试断言验真实值**：不写只覆盖 happy path 的弱测试；接口没起应用跑过，就不要在文档里写“已联调”。
- **前端样式收口**：颜色、圆角、间距只改 `src/styles/main.less` 的 `--xf-*` 变量，不在页面里散落魔法值。
- **AI 工具不限**：WorkBuddy、TraeCode CN、Claude Code、Cursor 都能用；提交前必须本地跑通编译与构建，工具不背这个锅。

## 已知边界

| 边界 | 说明 |
| --- | --- |
| 外呼调度器已仿真联调 | MySQL/Redis 真实实例、应用已启动、仿真 AMI 已验证登录、Originate、`linked_id`/`call_result` 回写；并发 2、呼叫间隔、时间窗外不下发、拨完自动结束、待重呼不误结束均已实测；真实 Asterisk/PJSIP/运营商外线、媒体质量未验证 |
| 外呼占用回收未实测 | 已有 60 分钟 stale 回收：`status=2` 且 `call_time` 超阈值会置为已拨打、结果 9999，释放并发位；阈值是否误伤长通话、回收 SQL 在真实长通话上的表现都未验证 |
| 定时启动只拉一次 | 暂停后 `auto_started` 仍为 1，下一个时间窗不会自动恢复；这是为避免暂停任务被自动拉起，产品口径仍需确认 |
| 任务自动结束 | 已实现：无待拨、拨打中、待重呼号码时自动结束，默认开启；事件丢失停在拨打中时仍要等 stale 回收 |
| 接口只验证核心链路 | 登录、代理、外呼分页、创建中继、创建任务、导入号码、启动、统计、结束、删除、临时任务状态机已验证；编辑、暂停、号码删除等未逐条验证 |
| 实时状态未接 | 坐席签入/通话/小休、中继注册状态都还没有从 AMI 事件回写并推给前端 |
| DID/中继租户归属 | `call_did` 已落地，DID 全局唯一并绑定租户/中继/路由；中继 host/auth 做应用层全局判重；AGI 在 `MixMonitor`/`answer` 前拒绝跨租户呼入；FastAGI 探针已实测 `DID_TENANT_MISMATCH`/`DID_NOT_CONFIGURED`/`DID_OK` 三条路径。真实 Asterisk `identify`、运营商送号格式未验 |
| 外呼不再误判 DID | DID 守卫只对 `type=1` 呼入执行；`type=2` 外呼不查 DID，避免非默认租户外呼被 `DID_NOT_CONFIGURED` 挂断 |
| DID 存量未迁移 | `call_number.type=2` 与 `call_did` 并存，旧入站号码不自动迁移；上线前要按实际归属人工生成 `call_did` |
| DID 变量来源未签名 | `XFHJ_TENANT` 由拨号计划设置，当前只校验“与端点租户冲突即拒绝”，没有签名/来源校验；拨号计划被改写仍可能伪造 |
| 路由执行只到代码 | Gate 1 已按 `call_route` 分派坐席/技能组/SIP/IVR；B4 叠加 DID 绑定路由优先；真实 AGI 呼入、坐席振铃、队列排队未验；放音目标返回 `VOICE_NOT_READY`；`extensions.conf` 仍未传 `routeId` |
| 构建覆盖 JAR 必须重启 | 不要在运行中的 JVM 上覆盖磁盘 JAR，否则会出现 `NoClassDefFoundError`。每次 package 后先停旧进程再启动 |
| 旧版升级需清 Redis | Java 包已改为 `com.qidiangk.xfhj`，旧缓存里的 `com.qidiangk.smart.*` 无法反序列化；升级前清空应用使用的 Redis 库，MySQL 业务数据不迁移 |
| 租户停用只挡业务 | `xfhj-aster` 业务路径已校验租户启用状态并返回 403，但 `xfhj-auth` 登录尚未检查 `enabled`；停用租户仍能拿到令牌，只是进不了业务 |
| 平台生命周期仍是两套入口 | 平台后台已提供租户新建/删除，底层复用底座 `/xfhj-system/core/tenant/add|delete`；删除前的默认租户、停用状态和资源用量守卫在前端编排，专用 `/platform/tenant` 生命周期接口未做。平台权限只认 `ShieldUtil.isRoot()`，没有独立权限码 |
| root 业务只看到默认租户 | B5 关闭根角色 `tenantSkip`，root 普通令牌的业务分页只返回 `000000`；代维其他租户必须先申请作用域令牌。这是有意的行为变更 |
| 报表未做 | 呼叫趋势、AI/人工占比、坐席效能、外呼达成都还没有 |
| Docker 未处理 | Jib 基础镜像仍是 `java:21-anolis`，与 `release 25` 字节码不匹配；本阶段不碰容器 |

这些不是“以后再说”的备注，而是当前版本的真实边界。要拿去接真实话务，先把调度器联调跑通、补上占用回收，再接实时链路，最后做一轮端到端验收。

## 路线图

| 优先级 | 事项 | 完成标志 |
| --- | --- | --- |
| P0 | 外呼调度器真实 PBX 验收 | 仿真链路的 Originate/回写已通；接真实 Asterisk 后，真实号码能按并发/时段/重呼拨出并回写；进程崩溃或事件丢失后号码不会永久卡在 `status=2` |
| P0 | AMI 实时状态 | 坐席、队列、中继状态可查询并推送到管理端 |
| P0 | 呼入路由真实 PBX 验收 | Gate 1 代码已落地；接真实 Asterisk 后，呼入号码能按 `call_route` 落到坐席/队列/IVR，振铃、排队、挂断原因、CDR 全链路可验收；放音目标可用 |
| P0 | 坐席工作台与 WebRTC 软电话 | 坐席能签入/签出、示闲/示忙/小休、接听/挂断、保持/转接/会议；浏览器 SIP over WSS 注册并双向音频 |
| P0 | 多租户隔离（B1–B7 已落地） | 双租户同分机号/同队列名可独立注册与呼入；跨租户业务接口 401/403；租户停用后业务 403；平台后台可查/启停/配额/进入/审计。剩余：创建/删除租户、登录侧停用校验、真实 PBX 双租户呼入验收 |
| P1 | 统计报表 | 呼叫趋势、AI/人工占比、坐席效能、外呼达成四张报表 |
| P2 | IVR 可视化编排 | 基于 `ivr_call_route.flow` 的节点编辑器与 schema 导出 |
| P2 | AI 技能/知识库管理 | 智能体技能、知识库、模型、音色、画像、变量可配 |
| P2 | 权限码与 CI | 菜单/按钮码对齐 `tb_core_function`，JDK 25 + Node 22 流水线 |

## 文档

| 文档 | 内容 |
| --- | --- |
| [`docs/00-命名规范.md`](docs/00-命名规范.md) | `xfhj-` 前缀、目录与文件命名 |
| [`docs/01-管理端前端脚手架.md`](docs/01-管理端前端脚手架.md) | 页面树、路由、设计变量、占位页替换记录 |
| [`docs/02-管理端接口清单.md`](docs/02-管理端接口清单.md) | 每个模块的接口、字段、校验与未完成项 |
| [`docs/03-技术栈基线.md`](docs/03-技术栈基线.md) | 版本矩阵、升级踩坑、压测与回退 |
| [`docs/04-中间件版本要求.md`](docs/04-中间件版本要求.md) | MySQL/Redis/Asterisk/Node 版本、端口、验收清单 |
| [`docs/05-外呼调度器.md`](docs/05-外呼调度器.md) | 外呼链路、时间窗、并发与重呼、AMI 回写、运行验收与已知限制 |
| [`docs/06-业务一致性与回归记录.md`](docs/06-业务一致性与回归记录.md) | 引用完整性、队列同步、主叫号、取号顺序与真实接口回归证据 |
| [`docs/07-项目进度台账.md`](docs/07-项目进度台账.md) | 阶段进度、模块状态矩阵、运行环境、未完成项与下一阶段计划 |
| [`docs/08-待办功能与测试清单.md`](docs/08-待办功能与测试清单.md) | 未完成功能、P0 真实链路验收、租户隔离 TC-MT-001~040、UI-01~13、环境依赖、风险与优化清单 |
| [`docs/09-基础加固与呼叫闭环.md`](docs/09-基础加固与呼叫闭环.md) | 基础加固边界、路由/状态/环境三处双源、ADR、Gate 0–3 与闭环验收 |
| [`docs/10-管理端对接与完成度评估.md`](docs/10-管理端对接与完成度评估.md) | 13 个页面逐页对接、110 个接口覆盖、当前运行环境实测、完成度加权、开源竞品矩阵、P0/P1/P2 需求与 UI 专项用例 |
| [`docs/11-完整实施计划与多租户方案.md`](docs/11-完整实施计划与多租户方案.md) | 完整 Gate 0–7 路线、多租户隔离/命名空间/平台运营/配额/迁移/测试矩阵、B5–B7 执行记录、竞品优势到需求映射 |
| [`docs/12-多租户隔离验收报告.md`](docs/12-多租户隔离验收报告.md) | 租户规则、21 项接口断言、9 个浏览器场景、数据体检与迁移演练、边界与复现命令 |
| [`scripts/build.ps1`](scripts/build.ps1) | 固定工具链，构建后端与前端，产物缺失即失败 |
| [`scripts/package.ps1`](scripts/package.ps1) | 收集 JAR、前端产物、SQL 与部署文件，生成 `release/xfhj-*.zip` |
| [`scripts/check-env.ps1`](scripts/check-env.ps1) | JDK/Maven/Node、后端关键类、配置错误、端口自检 |
| [`scripts/build.ps1`](scripts/build.ps1) | 固定工具链，构建后端与前端，产物缺失即失败 |
| [`docs/后端说明.md`](docs/后端说明.md) | 后端模块职责、本地构建与启动 |
| [`xfhj-admin-web/README.md`](xfhj-admin-web/README.md) | 管理端启动、代理、目录与前端约定 |

## 致谢

- [SmartCall](https://gitee.com/gdzWork/SmartCall)：Asterisk AI 语音内核与 jpower 底座，本仓库根目录后端模块的上游来源。
- [openCallHub](https://gitee.com/itxinfei/openCallHub-master)：坐席、技能组、号码池、路由等运营模型参考。
- jpower：权限、租户、菜单与微服务骨架。
- [Asterisk](https://www.asterisk.org/)：开源 PBX 与媒体能力。

## 许可

本项目仓库根目录已包含 Apache License 2.0 的 `LICENSE` 文件。底座 SmartCall 与参考项目 openCallHub 均为 Apache License 2.0，二次开发与分发需保留原版权声明、LICENSE 与 NOTICE；商用前请自行确认上游依赖的授权范围。
