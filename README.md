<div align="center">
  <a href="https://gitee.com/itxinfei/xfhj">
    <img src="docs/images/brand/readme-banner.jpg" alt="心飞呼叫 · 开源 AI 呼叫中心" width="100%" />
  </a>
  <p><strong>开源 AI 呼叫中心 · Asterisk 22 内核 · AI 与人工坐席同一条通话链 · 多租户运营台</strong></p>
  <p>
    <a href="https://gitee.com/itxinfei/xfhj"><img src="https://img.shields.io/badge/Gitee-xfhj-c71d23?style=flat-square&logo=gitee&logoColor=white" alt="Gitee"></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache--2.0-2563eb?style=flat-square" alt="License"></a>
    <img src="https://img.shields.io/badge/JDK-25-f97316?style=flat-square" alt="JDK 25">
    <img src="https://img.shields.io/badge/Spring%20Boot-3.5.16-6db33f?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot">
    <img src="https://img.shields.io/badge/Asterisk-22%20LTS-0ea5e9?style=flat-square" alt="Asterisk">
    <img src="https://img.shields.io/badge/Vue-3.5-42b883?style=flat-square&logo=vuedotjs&logoColor=white" alt="Vue">
    <img src="https://img.shields.io/badge/status-v1.0.9%20%C2%B7%20alpha-f59e0b?style=flat-square" alt="Status">
  </p>
  <p>
    <a href="#快速开始">快速开始</a> ·
    <a href="#界面预览">界面预览</a> ·
    <a href="#项目状态">项目状态</a> ·
    <a href="#架构">架构</a> ·
    <a href="#路线图">路线图</a> ·
    <a href="#文档">文档</a>
  </p>
</div>

心飞呼叫不是把两个开源项目做代码级拼接，而是把 **Asterisk 语音内核、AI 实时语音、人工坐席运营和多租户平台** 收进一套可编译、可打包、可继续演进的工程。后端、管理端、SQL、部署脚本同仓维护，不依赖外部底座，也没有补丁层。

| Maven 模块 | 接口路由 | 真实页面 | 多租户断言 |
| :---: | :---: | :---: | :---: |
| **17** | **110** | **13** | **21** |
| 后端 + 前端单仓构建 | 登录、话务、外呼、平台接口 | 坐席、路由、话单、智能体等 | 隔离、跨租户、停用拦截 |

## 为什么是心飞呼叫

开源呼叫中心常见两个极端：传统 PBX 管理台有话务、没 AI；AI 语音项目有模型、没运营台。多租户又大多停在应用层过滤，队列、中继、分机仍然共用。心飞呼叫把这三件事落到同一条链路上。

| 维度 | 心飞呼叫 | 常见做法 |
| --- | --- | --- |
| **语音内核** | Asterisk 22 LTS，PJSIP / AGI / AudioSocket / AMI 全链路；信令、媒体、队列、录音、CDR 都在 PBX 里完成 | 管理台功能齐全，但 AI 实时语音要另起一套 |
| **AI 与人工** | AI 语音和人工坐席共用中继、路由、录音与话单，不分成两套系统记账 | AI 外呼 Demo 与人工坐席各自一套，数据对不上 |
| **多租户** | 业务表按 `tenant_code` 隔离，队列、分机、中继、DID 带租户命名空间；跨租户写 401，停用租户业务 403 | 只做查询过滤，物理资源仍混用 |
| **交付方式** | 单仓库、单 JAR、单部署包；`build.ps1` + `package.ps1` 固化构建与打包 | 多仓库、补丁覆盖、升级靠手工同步 |
| **技术栈** | JDK 25、Spring Boot 3.5.16、MyBatis-Flex 1.11.8、Vue 3.5.46、Vite 8.3.8 | 为了兼容旧环境把版本压回去，二次开发先背历史包袱 |
| **可验证性** | 环境自检、接口清单、进度台账、多租户验收报告、构建打包脚本全部入库 | 只有功能截图，没有验收证据和真实边界 |

当前版本：**能编译、能启动、能打包，核心链路已联调；真实运营商外线和生产级实时坐席仍未验收。** 边界写在[项目状态](#项目状态)里，不藏在文档角落。

## 界面预览

<table>
  <tr>
    <td width="50%"><img src="docs/images/readme-seat.png" alt="坐席管理" /></td>
    <td width="50%"><img src="docs/images/readme-outbound.png" alt="外呼任务" /></td>
  </tr>
  <tr>
    <td align="center"><b>坐席管理</b><br><sub>工号、分机、SIP 账号、并发与启停</sub></td>
    <td align="center"><b>外呼任务</b><br><sub>任务状态、号码进度、并发与时间窗</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/images/readme-agent.png" alt="AI 智能体" /></td>
    <td width="50%"><img src="docs/images/readme-tenant.png" alt="多租户平台" /></td>
  </tr>
  <tr>
    <td align="center"><b>AI 智能体</b><br><sub>模型、音色、提示词与启停配置</sub></td>
    <td align="center"><b>多租户平台</b><br><sub>租户、配额、资源用量与审计</sub></td>
  </tr>
</table>

## 项目状态

**状态说明：** 🟢 可用　🟡 代码完成，待真实 PBX / 外线验收　🔵 规划中

| 模块 | 状态 | 已经落地 | 待补 |
| --- | :---: | --- | --- |
| 话务资源 | 🟢 | 坐席、技能组、队列、号码池、中继、DID、路由、语音文件、日程 | 号码在中继上的可用性校验 |
| 呼入链路 | 🟡 | `call_route` 分派坐席/技能组/SIP/IVR，DID 归属优先 | 真实振铃、排队、放音目标、挂断原因 |
| 外呼任务 | 🟡 | 任务配置、导入去重、并发/间隔/时间窗、Originate、AMI 回写、超时回收、自动结束 | 真实 Asterisk / PJSIP / 运营商外线 |
| AI 智能体 | 🟡 | 模型、音色、开场语、提示词、VAD、启停 | 技能、知识库、画像、变量管理 |
| 多租户与平台 | 🟢 | 租户隔离、启停、配额、作用域令牌、平台审计、登录停用校验、后端删除守卫；21 项回归通过 | 专用平台生命周期接口、真实 PBX 联调 |
| 管理端 | 🟢 | 13 个业务页接真实接口，前后端 110 个路由已对齐 | 系统页、软电话、实时看板、报表 |
| 坐席工作台 | 🔵 | — | 签入签出、示忙示闲、接听挂断、保持转接会议、WebRTC |
| 实时监控 | 🔵 | — | 坐席/队列/中继状态、监听/耳语/强插 |
| 报表与 IVR 编排 | 🔵 | 底座已有 `ivr_call_route.flow` JSON | 呼叫趋势、AI/人工占比、坐席效能、节点编辑器 |

### 这个版本的真实边界

| 边界 | 说明 |
| --- | --- |
| 真实 PBX 未验收 | 外呼调度器用仿真 AMI 跑通 Originate 和结果回写；真实 Asterisk/PJSIP、运营商中继、媒体质量还没接 |
| DID 存量不自动迁移 | `call_number.type=2` 与 `call_did` 并存，上线前要按实际归属人工生成 `call_did` |
| 容器镜像未实测 | Jib 基础镜像已切到 `eclipse-temurin:25-jre`，和 `release 25` 对齐；本机未跑镜像构建，当前仍以 JAR/ZIP 部署为主 |

## 架构

<img src="docs/images/readme-architecture.jpg" alt="心飞呼叫架构图" width="100%" />

分层原则只有三条：

- **Asterisk 管通话**：信令、媒体、排队、录音交给 PBX，不在应用层模拟电话。
- **xfhj-aster 管链路**：AGI、AudioSocket、AMI、AI 会话与业务规则。
- **管理端管运营**：坐席、技能组、号码、路由、中继、外呼、话单、智能体配置。

业务表和实时配置分开：`call_*` 存业务口径，`ps_*`、`queues`、`queue_members` 由服务端下发到 Asterisk realtime，避免“页面一套、PBX 一套”。

## 快速开始

前置：JDK 25、Maven 3.9.x、Node 22.12+、MySQL 8.0+、Redis 7.x；完整联调再准备 Asterisk 22。

```powershell
git clone https://gitee.com/itxinfei/xfhj.git
cd xfhj
```

### 1. 建库

```powershell
# 顺序不能反：底座表要先存在
mysql -uroot -p smartaster < sql/base/mysql_create_core.sql
mysql -uroot -p smartaster < sql/base/mysql_smartaster.sql
mysql -uroot -p smartaster_asterisk < sql/base/mysql_asterisk.sql
mysql -uroot -p smartaster_asterisk < sql/xfhj-db-cdr-time-columns.sql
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

## 关键约定

| 约定 | 原因 |
| --- | --- |
| `call_seat` 是人工坐席，`call_agent` 是 AI 智能体 | 接口、页面和权限模型分开，不混成一个“坐席”概念 |
| `call_route` 决定号码进哪条业务线，`ivr_call_route` 决定进线后走哪张流程图 | 两层路由职责不同，排障时先看号码归属再看流程 |
| 外呼中继统一 `trunk_<中继ID>` | 拨号串为 `PJSIP/<被叫>@trunk_<ID>`，与底座 `OutAgiHandler` 一致 |
| DID 归属只认 `call_did` | DID 全局唯一，绑定租户、入站中继和可选路由；`call_number` 只做外呼显号 |
| 入站租户在录音前判定 | `XFHJ_TENANT` → 中继端点 `tenantid` → `call_did`，冲突拒绝 |
| 可清空字段走全字段 SQL | `updateById` 会忽略 null，清空开场语、周末时段要用专用 Mapper |

## 技术栈

| 层 | 技术 |
| --- | --- |
| 管理端 | Vue 3.5.46、Vite 8.3.8、TypeScript 5.9.3、Ant Design Vue 4.2.6、Pinia |
| 服务端 | JDK 25、Spring Boot 3.5.16、MyBatis-Flex 1.11.8、jpower 3.0.7 |
| 话务 | Asterisk 22 LTS、PJSIP、AGI、AMI、AudioSocket |
| 数据 | MySQL 8.0+、Redis 7.x |

## 路线图

| 优先级 | 事项 | 完成标志 |
| :---: | --- | --- |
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
| [`docs/images/brand/README.md`](docs/images/brand/README.md) | Logo、App 图标、16 枚模块图标、Banner 与空状态插画 |

构建、自检、打包分别见 [`scripts/build.ps1`](scripts/build.ps1)、[`scripts/check-env.ps1`](scripts/check-env.ps1)、[`scripts/package.ps1`](scripts/package.ps1)；后端模块说明见 [`docs/后端说明.md`](docs/后端说明.md)。

## 参与贡献

- **报 Bug / 提需求**：在 [Gitee Issues](https://gitee.com/itxinfei/xfhj/issues) 附版本、日志和复现步骤。
- **提 PR**：一个 PR 只做一件事；先跑通后端构建或前端 `npm run build`，别把编译问题留给维护者。
- **改协议/表结构**：先开 Issue 对齐兼容范围、迁移方式和回滚方式，再动代码。

如果这个项目对你有用，欢迎 Star、提 Issue，或者把真实 Asterisk 联调踩坑补进文档。

## 致谢

- [SmartCall](https://gitee.com/gdzWork/SmartCall)：Asterisk AI 语音内核与 jpower 底座，本仓库后端模块的上游来源。
- [openCallHub](https://gitee.com/itxinfei/openCallHub-master)：坐席、技能组、号码池、路由等运营模型参考。
- jpower：权限、租户、菜单与微服务骨架。
- [Asterisk](https://www.asterisk.org/)：开源 PBX 与媒体能力。

## 许可

仓库根目录包含 Apache License 2.0 的 [`LICENSE`](LICENSE)。底座 SmartCall 与参考项目 openCallHub 同为 Apache License 2.0，二次开发与分发需保留原版权声明、LICENSE 与 NOTICE；商用前请自行确认上游依赖的授权范围。
