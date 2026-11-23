# 心飞呼叫 · xfhj

> 基于 Asterisk 22 的 AI 呼叫中心，把 AI 语音、人工坐席和多租户运营台做进同一套工程。
>
> 不是两个开源项目的代码拼接，而是一套能编译、能打包、能继续演进的业务系统。

## 核心优势

**1. 真 Asterisk 内核，不做“网页呼叫中心”**

信令、媒体、队列、录音、CDR 都落在 Asterisk 22 上，后端接的是 PJSIP、AGI、AudioSocket、AMI 全链路，不是在浏览器里模拟一通电话。

**2. AI 与人工共用一条通话链**

AI 语音和人工坐席走同一套中继、路由、录音与话单，不分成两套系统各自记账。这是很多“AI 外呼 Demo”和传统呼叫中心都没做顺的地方。

**3. 多租户落到物理资源，不只在表里加字段**

除了业务表按 `tenant_code` 隔离，队列、分机、中继、DID 也带租户命名空间；跨租户写接口返回 401，停用租户业务返回 403。双租户回归 21 项已跑通。

**4. 单仓库、一次构建、一个发布包**

17 个 Maven 模块和 Vue 管理端都在仓库根目录，没有“补丁层 + 外部底座”，也没有二级后端目录。一条 `build.ps1` 出 JAR，一条 `package.ps1` 出 ZIP。

**5. 技术栈够新，二次开发不背历史包袱**

JDK 25、Spring Boot 3.5.16、MyBatis-Flex 1.11.8、Vue 3.5.46、Vite 8.3.8。没有为了兼容旧环境把版本压回去。

**6. 文档、脚本和验收记录都在仓库里**

接口清单、进度台账、多租户验收报告、环境自检、构建打包脚本齐全；没做完的能力也明确写出来，不靠“即将支持”撑门面。

当前版本一句话：**能编译、能启动、能打包、核心链路已联调；真实运营商外线和生产级实时坐席链路还没验收，不是开箱即上线的成品。**

## 和常见方案的区别

| 维度 | 常见 PBX 管理台 | 纯 AI 语音项目 | 心飞呼叫 |
| --- | --- | --- | --- |
| 语音内核 | FreeSWITCH 或 Asterisk，AI 能力弱 | AudioSocket  Demo，缺运营能力 | Asterisk 全链路 + AI 语音 |
| 运营模型 | 坐席、队列、中继较完整 | 基本没有 | 坐席、技能组、号码池、中继、DID、路由、外呼、CDR |
| 多租户 | 多数停在应用层过滤 | 多数不做 | 业务表 + 队列/分机/中继/DID 命名空间 |
| 交付方式 | 多仓库、补丁式升级 | 单点 Demo | 单仓库、单 JAR、单部署包 |

直接拿传统 PBX 管理台，要自己补 AI 实时语音；直接拿 AI 语音项目，要从零补运营后台。心飞呼叫选的是“内核 + 管理端”分层，把两边的短板一次补齐。

## 架构

```text
浏览器
  │  /api
  ▼
xfhj-admin-web              Vue 3.5 / Vite 8 / ant-design-vue 4
  │
  ▼
xfhj-boot :9999             Spring Boot 3.5 / JDK 25 / jpower 3.0.7
  ├─ xfhj-aster             AGI / AudioSocket / AMI / CDR / 呼叫中心业务
  ├─ MySQL 8.0              业务表、话单、Asterisk realtime
  └─ Redis 7.x              会话、缓存、坐席状态
             ▲
             │ SIP 5060 / AMI 5038 / AGI 4573 / AudioSocket 8091
             ▼
Asterisk 22 LTS             分机、队列、中继、录音、媒体流
```

分层原则只有三条：

- **Asterisk 管通话**：信令、媒体、排队、录音交给 PBX。
- **xfhj-aster 管链路**：AGI、AudioSocket、AMI、AI 会话与业务规则。
- **管理端管运营**：坐席、技能组、号码、路由、中继、外呼任务、话单、智能体配置。

业务表和实时配置也分开：`call_*` 存业务口径，`ps_*`、`queues`、`queue_members` 由服务端下发到 Asterisk realtime，避免两套数据各说各话。

## 现在能做什么

截至 2026-11-23：后端 15 个 Controller、110 个路由映射；前端 13 个真实页面、8 个占位页；13 张 `call_*` 业务表。

| 能力 | 状态 | 说明 |
| --- | --- | --- |
| 话务资源 | 已落地 | 坐席、技能组、队列、号码池、中继、DID、号码路由、语音文件、日程 |
| 呼入链路 | 代码闭环 | `call_route` 可分派坐席/技能组/SIP/IVR，DID 归属优先；真实振铃、排队和放音目标待 PBX 验收 |
| 外呼任务 | 已落地 | 任务配置、号码导入去重、并发/间隔/时间窗、Originate、AMI 回写、超时回收、自动结束 |
| AI 智能体 | 基础管理 | 模型、音色、开场语、提示词、VAD、启停；技能、知识库、画像等管理未做 |
| 多租户与平台 | B1–B7 | 租户隔离、启停、配额、作用域令牌、平台审计；21 项回归通过 |
| 管理端 | 主体可用 | 13 个业务页已接真实接口；系统页、软电话、实时看板、报表仍未接 |

完整字段与未完成项见 [`docs/02-管理端接口清单.md`](docs/02-管理端接口清单.md)，逐页完成度见 [`docs/10-管理端对接与完成度评估.md`](docs/10-管理端对接与完成度评估.md)。

## 还没跨过的门槛

这些不是“以后再说”的备注，是当前版本的真实边界：

- **真实 PBX 与外线未验收**：外呼调度器目前用仿真 AMI 跑通 Originate 和结果回写；真实 Asterisk/PJSIP、运营商中继、媒体质量还没接。
- **实时能力缺一条腿**：坐席签入/示忙/通话状态、队列和中继状态还没从 AMI 回写并推给前端；WebRTC 软电话、监听/耳语/强插未做。
- **报表和 IVR 编辑器未做**：呼叫趋势、AI/人工占比、坐席效能、外呼达成没有；IVR 只有底座 JSON 和 CRUD，没有节点编辑器。
- **两处租户缺口**：停用租户仍可登录拿到令牌；平台删除租户的守卫只在前端，后端专用生命周期接口未做。
- **存量 DID 不自动迁移**：`call_number.type=2` 与 `call_did` 并存，上线前要按实际归属人工生成 `call_did`。
- **容器未收口**：Jib 基础镜像仍是 Java 21，和 `release 25` 字节码不匹配；本阶段以 JAR 和 ZIP 部署为主。

## 快速开始

前置：JDK 25、Maven 3.9.x、Node 22.12+、MySQL 8.0+、Redis 7.x；完整联调再准备 Asterisk 22。

### 1. 建库

```powershell
# 顺序不能反：底座表要先存在
mysql -uroot -p smartaster < sql/base/mysql_create_core.sql
mysql -uroot -p smartaster < sql/base/mysql_smartaster.sql
mysql -uroot -p smartaster_asterisk < sql/base/mysql_asterisk.sql
mysql -uroot -p smartaster < sql/xfhj-db-call-center.sql

# 增量脚本只执行一次
mysql -uroot -p smartaster < sql/xfhj-db-outbound-scheduler.sql
```

### 2. 编译并启动后端

```powershell
.\scripts\check-env.ps1
mvn -B -pl xfhj-boot -am -DskipTests package
java -jar .\xfhj-boot\target\xfhj-boot-exec.jar
# 默认 http://127.0.0.1:9999
```

数据库和 Redis 连接按 [`docs/04-中间件版本要求.md`](docs/04-中间件版本要求.md) 配置。默认演示账号由底座种子数据创建，首次登录后请改密。

### 3. 启动管理端

```powershell
cd xfhj-admin-web
npm ci
npm run dev
# http://localhost:3008，/api 代理到 127.0.0.1:9999
```

### 4. 构建与打包

```powershell
.\scripts\build.ps1              # 后端 + 前端
.\scripts\build.ps1 -SkipFrontend # 只构建后端
.\scripts\package.ps1            # 生成 release/xfhj-*.zip
```

`build.ps1` 固定 JDK 25 与 Maven 3.9.16；前端构建会先跑 `vue-tsc --noEmit`，类型不过不会产出 `dist`。

## 工程结构

```text
xfhj/
├── pom.xml                  # 后端父 POM
├── xfhj-boot/               # 启动模块，产出 xfhj-boot-exec.jar
├── xfhj-aster/              # Asterisk 内核与呼叫中心业务
├── xfhj-auth/               # 登录与令牌
├── xfhj-upms/               # 用户、角色、菜单、租户
├── xfhj-gateway/            # 网关
├── xfhj-common/             # 公共组件
├── xfhj-api/                # 服务间接口
├── xfhj-ops/                # 运维模块
├── xfhj-maxkb/              # 知识库集成
├── xfhj-admin-web/          # Vue 管理端
├── sql/                     # base/ 底座脚本 + xfhj-db-*.sql 业务迁移
├── scripts/                 # 构建、验收脚本与 deploy/ 部署资产
├── docs/                    # 需求、规范、接口与验收文档
└── release/                 # 构建产物，Git 忽略
```

命名规则：本项目自有文件和目录用 `xfhj-` 前缀，`docs`、`sql`、`scripts` 这类通用目录不加。详见 [`docs/00-命名规范.md`](docs/00-命名规范.md)。

## 关键约定

- **坐席和智能体不是一回事**：`call_seat` 是人工坐席，`call_agent` 是 AI 智能体，接口和页面分开。
- **两层路由**：`call_route` 决定号码进哪条业务线，`ivr_call_route` 决定进线后走哪张流程图。
- **外呼中继统一 `trunk_<中继ID>`**：拨号串是 `PJSIP/<被叫>@trunk_<ID>`，和底座 `OutAgiHandler` 一致。
- **DID 归属只认 `call_did`**：DID 全局唯一，绑定租户、入站中继和可选路由；`call_number` 只做外呼显号和号码池。
- **入站租户在录音前判定**：`XFHJ_TENANT` → 中继端点 `tenantid` → `call_did`，冲突拒绝；非默认租户没有 DID 直接挂断。
- **可清空字段必须走全字段 SQL**：`updateById` 会忽略 null，清空开场语、周末时段这类可选值要用专用 Mapper。

## 路线图

| 优先级 | 事项 | 完成标志 |
| --- | --- | --- |
| P0 | 外呼调度器真实 PBX 验收 | 真实号码按并发/时段/重呼拨出并回写；崩溃或事件丢失后不永久卡在 `status=2` |
| P0 | AMI 实时状态 | 坐席、队列、中继状态可查询并推送到管理端 |
| P0 | 呼入路由真实 PBX 验收 | 按 `call_route` 落到坐席/队列/IVR，振铃、排队、挂断原因、CDR 全链路可验 |
| P0 | 坐席工作台与 WebRTC 软电话 | 签入签出、示忙示闲、接听挂断、保持转接会议、浏览器双向音频 |
| P1 | 统计报表 | 呼叫趋势、AI/人工占比、坐席效能、外呼达成 |
| P2 | IVR 可视化编排 | 基于 `ivr_call_route.flow` 的节点编辑器与 schema 导出 |
| P2 | AI 技能与知识库 | 技能、知识库、模型、音色、画像、变量可配 |
| P2 | 权限码与 CI | 菜单/按钮码对齐 `tb_core_function`，JDK 25 + Node 22 流水线 |

## 文档

| 文档 | 内容 |
| --- | --- |
| [`docs/02-管理端接口清单.md`](docs/02-管理端接口清单.md) | 各模块接口、字段、校验与未完成项 |
| [`docs/03-技术栈基线.md`](docs/03-技术栈基线.md) | 版本矩阵、升级踩坑与回退 |
| [`docs/04-中间件版本要求.md`](docs/04-中间件版本要求.md) | MySQL/Redis/Asterisk/Node 版本、端口与验收清单 |
| [`docs/05-外呼调度器.md`](docs/05-外呼调度器.md) | 外呼链路、时间窗、并发重呼与 AMI 回写 |
| [`docs/07-项目进度台账.md`](docs/07-项目进度台账.md) | 阶段进度、模块状态与下一阶段计划 |
| [`docs/08-待办功能与测试清单.md`](docs/08-待办功能与测试清单.md) | P0 验收、租户隔离用例、UI 用例与风险清单 |
| [`docs/10-管理端对接与完成度评估.md`](docs/10-管理端对接与完成度评估.md) | 逐页对接、接口覆盖与完成度加权 |
| [`docs/12-多租户隔离验收报告.md`](docs/12-多租户隔离验收报告.md) | 21 项接口断言、浏览器场景与迁移演练 |

构建、自检、打包分别见 [`scripts/build.ps1`](scripts/build.ps1)、[`scripts/check-env.ps1`](scripts/check-env.ps1)、[`scripts/package.ps1`](scripts/package.ps1)；后端模块说明见 [`docs/后端说明.md`](docs/后端说明.md)。

## 致谢

- [SmartCall](https://gitee.com/gdzWork/SmartCall)：Asterisk AI 语音内核与 jpower 底座，本仓库后端模块的上游来源。
- [openCallHub](https://gitee.com/itxinfei/openCallHub-master)：坐席、技能组、号码池、路由等运营模型参考。
- jpower：权限、租户、菜单与微服务骨架。
- [Asterisk](https://www.asterisk.org/)：开源 PBX 与媒体能力。

## 许可

仓库根目录包含 Apache License 2.0 的 `LICENSE`。底座 SmartCall 与参考项目 openCallHub 同为 Apache License 2.0，二次开发与分发需保留原版权声明、LICENSE 与 NOTICE；商用前请自行确认上游依赖的授权范围。
