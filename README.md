<div align="center">
  <a href="https://gitee.com/itxinfei/itxinfei-callcenter">
    <img src="docs/brand/banner.png" alt="心飞呼叫 · ITXINFEI CALL CENTER" width="100%"/>
  </a>

  <h1>心飞呼叫 · 开源 AI 呼叫中心</h1>
  <p><strong>Asterisk 22 内核 · AI 与人工同一条通话链 · 多租户运营台 · 单仓单包交付</strong></p>

  <p>
    <a href="https://gitee.com/itxinfei/itxinfei-callcenter"><img src="https://img.shields.io/badge/Gitee-itxinfei--callcenter-c71d23?style=flat-square&logo=gitee&logoColor=white" alt="Gitee"></a>
    <a href="https://gitee.com/itxinfei/itxinfei-callcenter/stargazers"><img src="https://gitee.com/itxinfei/itxinfei-callcenter/badge/star.svg?theme=gvp" alt="star"></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-2563eb?style=flat-square" alt="License"></a>
    <img src="https://img.shields.io/badge/JDK-25-f97316?style=flat-square" alt="JDK 25">
    <img src="https://img.shields.io/badge/Spring%20Boot-4.0.10-6db33f?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot">
    <img src="https://img.shields.io/badge/Asterisk-22%20LTS-0ea5e9?style=flat-square" alt="Asterisk">
    <img src="https://img.shields.io/badge/Vue-3.5-42b883?style=flat-square&logo=vuedotjs&logoColor=white" alt="Vue">
    <img src="https://img.shields.io/badge/status-v1.0.9%20%C2%B7%20alpha-f59e0b?style=flat-square" alt="Status">
  </p>

  <p>
    <b>GitHub Pages</b>　
    <a href="https://itxinfei-callcenter.pages.dev/"><b>🌐 官网</b></a> ·
    <a href="https://itxinfei-callcenter.pages.dev/demo/admin/"><b>🖥 后台演示</b></a> ·
    <a href="https://itxinfei-callcenter.pages.dev/demo/admin/softphone"><b>📞 H5 软电话</b></a>
    <br/>
    <b>Cloudflare</b>　
    <a href="https://itxinfei-callcenter.pages.dev/"><b>🌐 官网</b></a> ·
    <a href="https://itxinfei-callcenter.pages.dev/demo/admin/"><b>🖥 后台演示</b></a> ·
    <a href="https://itxinfei-callcenter.pages.dev/demo/admin/softphone"><b>📞 H5 软电话</b></a>
  </p>

  <p align="center"><b>简体中文</b> · <a href="README.en.md">English</a></p>

  <p align="center"><sub>演示站为静态 mock 数据，不连接真实 Asterisk / 后端；入口访问码 <code>itxinfei</code>（Cloudflare 与 GitHub Pages 一致），后台与软电话均为 <code>admin / 123456</code> 已预填，点登录即可进入。完整话务能力需按「启动」部署 MySQL / Redis / Asterisk 22。当前为 <b>v1.0.9 alpha</b>，外呼 / 呼入外线验收与坐席工作台仍在推进，见[边界](#边界)。</sub></p>
</div>

---

> **⚠️ 先说清楚：克隆下来跑不起来是正常的**
>
> 本仓库只开放源码，不含建库脚本。数据库表结构与初始化数据随商业授权 / 私有化部署交付，克隆后启动连不上数据源属于预期现象，不是文件漏传。
>
> - **只想知道长什么样** → 点上面的演示地址，静态 mock 数据，不用装任何东西。
> - **要能真跑起来** → 拿预置虚拟机镜像（数据库、缓存、注册中心、消息队列全部配好，导入即用），或走私有化交付同时获取建库脚本。
> - **只想读代码、看架构** → 完全不受影响。
>
> 联系方式见文末。

## 60 秒看懂

电话进来，交给 AI 或人工，记好账、分好租户——全在一套能编译、能打包、能继续演进的工程里。心飞呼叫把 **Asterisk 22 话务内核**、**AI 智能体**与**人工坐席运营台**放进同一条通话链：PJSIP 信令、AGI 控制、AudioSocket 媒体流、AMI 事件四件套在 PBX 内完成呼入、呼出、排队、录音与 CDR，应用层不模拟电话；管理端用 Vue 3 + Ant Design Vue + sip.js 提供坐席、技能组、号码、中继、路由、外呼、话单、智能体与多租户运营能力。

| 你关心的事 | 心飞呼叫怎么解 |
| --- | --- |
| AI 客服和人工坐席两套系统，转接就断线 | AI 与人工走同一条通话链，转接不换系统 |
| 多租户共用一套，数据和话单串味 | 租户隔离、启停、配额、作用域令牌与平台审计，仓库文档记录 26 项隔离回归 |
| 没配大模型 Key 就起不来 | 启动早期按厂商判断，缺 Key 自动排除 AI 自动配置，退化为规则匹配 |
| 呼叫中心版本老旧、Asterisk 停在旧版 | Asterisk 22 LTS 内核，全仓单包交付，可编译可打包 |
| 界面东拼西凑、窄屏没法看 | 设计 token 写在 [`DESIGN.md`](DESIGN.md)，390px 窄屏表格转卡片 |

> 这是一套**面向学习与二次开发的 AI 呼叫中心工程（alpha）**，不是已通过真实运营商外线验收的商用成品；在线演示为静态 mock，真实通话需 Asterisk 与 SIP 外线，见文末[边界](#边界)。

---

## 三条主线

```text
通话主线  SIP 终端 / 浏览器软电话(sip.js) → Asterisk 22（PJSIP/AGI/AMI/AudioSocket）
          → itxinfei-callcenter-aster（链路控制 · AI 会话 · 业务规则）→ CDR / 录音 / 话单 → 坐席工作台
运营主线  admin-web(3008) → boot 单体(9010) → 坐席/技能组/队列/号码池/中继/DID/路由/外呼/话单/智能体/多租户
工程主线  11 个根 Maven 模块（api/auth/gateway/upms/ops/platform-common/platform-auth/common/boot/aster/maxkb）
          + admin-web 前端 + scripts 脚本 + sql/（gitignore，不入库）+ aster/src/main/python（ASR/TTS）
```

以上是模块职责与调用关系的梳理；真实呼入呼出、媒体流与 AI 实时语音需 Asterisk / 外线 / 大模型 Key，运行时行为未在本轮端到端验证，见[边界](#边界)。

---

## 关键数字

| 指标 | 结果 | 口径 |
| --- | --- | --- |
| 根 Maven 模块 | **11 个** | 根 `pom.xml` 的 `<module>` 实测（2026-12-19） |
| 启动类 | **12 个** | boot 单体聚合 + gateway / auth / upms 三服务 / ops 三服务 / aster / maxkb / platform 等 |
| Java 源文件 | **1546 个** | 不含 `target/`，2026-12-19 实测 |
| Controller / Mapper | **74 个 / 102 个** | `*Controller.java`、`*Mapper.java` 实测（持久层为 MyBatis-Flex） |
| 前端工程 | **1 个（67 个 `.vue`）** | `itxinfei-callcenter-admin-web`，Element Plus + sip.js，dev 端口 3008 |
| 在线演示端 | **4 个** | 后台 admin、坐席 agent、大屏 screen、静态资源 assets；后台含 H5 软电话页 |
| 服务端口 | 单体 **9010** · 网关 **9000** · 前端 **3008** | 其余微服务 9001/9002/9003/9004/9011/8868/17000/18000，见[启动](#启动) |
| 截图资产 | **46 张** | `docs/screenshots/` 多宽度实拍（1024/1440/2560/390），2026-12 整理 |
| 技术基线 | **Boot 4.0.10 / JDK 25** | MyBatis-Flex 1.11.8 · Spring Cloud Alibaba 2025.1.0.0 · Nacos 3.3.1 · Vue 3.5.46 |
| 构建验证 | **compile 通过** | 2026-12-19 本机根工程 `mvn -DskipTests compile` EXIT=0 |

<sub>数字来自仓库源码、`pom.xml`、`package.json` 与本机构建统计，是工程结构统计，不是性能压测数据；旧文档披露的「48 个前端路由入口、348 个接口映射、26 项多租户隔离回归」来自仓库 `docs/` 验收文档，本轮未逐一重跑。</sub>

---

## 为什么选它

| 差异点 | 做到什么 |
| --- | --- |
| **Asterisk 全链路** | PJSIP 信令、AGI 控制、AudioSocket 媒体流、AMI 事件四件套，呼入 / 呼出 / 排队 / 录音 / CDR 在 PBX 内完成 |
| **AI 与人工同链** | AI 智能体（模型 / 音色 / 提示词 / VAD / 实时会话 / 打断 / 静默 / 挂机）与人工坐席共用通话链，支持 MaxKB 知识库与百炼实时语音 |
| **多租户运营台** | 租户隔离、启停、配额、作用域令牌、平台审计；仓库文档记录 26 项隔离回归 |
| **AI 可降级** | 不填 `DASHSCOPE_API_KEY` 也能启动，缺 Key 自动跳过 AI 自动配置并退化为规则匹配，配置页给出引导 |
| **外呼 / 话务运营完整** | 坐席、技能组、队列、号码池、中继、DID、路由、语音文件、日程、外呼任务（导入去重 / 并发 / 时间窗 / 重呼）、黑名单、Webhook、SLA 报表 |
| **前端工程化** | Vue 3.5 + Vite 8 + TypeScript 6 + Ant Design Vue 4.2.6 + Pinia + sip.js，67 个 `.vue`，含 H5 软电话与 390px 窄屏适配 |
| **文档与验收扎实** | `docs/` 下 00–64 编号文档覆盖测试验收、账号手册、Boot4 升级、压测基线、仿真链路、生产就绪评估与代码审计 |
| **单仓单包交付** | 后端、管理端、部署脚本、压测工具与验收文档同仓维护，`scripts/package.ps1` 产出 release zip |

<details>
<summary>展开：模块全景与前端明细</summary>

### 后端根模块（11 个）

| 模块 | 职责 |
| --- | --- |
| `itxinfei-callcenter-boot` | 单体聚合启动器（`BootStartApplication`，默认 9010，`-pl boot -am` 构建） |
| `itxinfei-callcenter-gateway` | Spring Cloud Gateway 网关（9000，微服务拆分形态） |
| `itxinfei-callcenter-auth` / `itxinfei-callcenter-platform-auth` | 认证与平台鉴权 |
| `itxinfei-callcenter-upms` | 用户 / 系统 / 资源（system 9002、user 9003、resource 9004） |
| `itxinfei-callcenter-ops` | 运营运维：admin(8868)、doc(18000)、log(17000) |
| `itxinfei-callcenter-aster` | Asterisk 链路与 AI 会话（9010/9011），含 Python ASR/TTS 子服务 |
| `itxinfei-callcenter-maxkb` | MaxKB 知识库集成（9011） |
| `itxinfei-callcenter-api` / `itxinfei-callcenter-common` / `itxinfei-callcenter-platform-common` | 对外 API、公共组件与平台公共模型 |

### 前端

| 目录 | 包名 | 技术栈 | 说明 |
| --- | --- | --- | --- |
| `itxinfei-callcenter-admin-web` | `itxinfei-callcenter-admin-web` | Vue 3.5.46 · Vite 8.4.1 · TypeScript 6.0.3 · Ant Design Vue 4.2.6 · Pinia 4.1.0 · vue-router 5.6.0 · sip.js 0.21.2 · Axios · dayjs | 运营后台 + H5 软电话，`npm run dev`（3008） |

</details>

---

## 界面

> ⚠️ 以下为仓库自带静态演示站 `docs/demo/` 的 **mock 截图**（2026-12 整理，多宽度实拍），数据为前端假数据，**不对接真实 Asterisk / 后端、非 192.168.20.88 运行环境**；真实话单、外呼与录音需后端 + Asterisk 部署后替换。完整 46 张见 [`docs/screenshots/`](docs/screenshots/)。

<table>
<tr>
<td align="center" width="33%">
  <img src="docs/screenshots/outbound-task-1440.png" alt="外呼任务" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>外呼任务</b> · 任务配置 / 导入 / 并发与时间窗</sub>
</td>
<td align="center" width="33%">
  <img src="docs/screenshots/cdr-turns-1440.png" alt="通话记录" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>通话记录 CDR</b> · 话单与通话轮次</sub>
</td>
<td align="center" width="33%">
  <img src="docs/screenshots/report-ai-share-1440.png" alt="AI 报表" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>AI 通话报表</b> · 人机占比与分享</sub>
</td>
</tr>
<tr>
<td align="center" width="33%">
  <img src="docs/screenshots/sla-report-1440.png" alt="SLA 报表" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>SLA 报表</b> · 坐席工时与服务水平</sub>
</td>
<td align="center" width="33%">
  <img src="docs/screenshots/webhook-list-1440.png" alt="Webhook" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>Webhook 订阅</b> · 事件回调与日志</sub>
</td>
<td align="center" width="33%">
  <img src="docs/screenshots/dnc-list-1440.png" alt="黑名单" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>黑名单 DNC</b> · 号码与前缀校验</sub>
</td>
</tr>
</table>

完整可点界面见[在线演示](https://itxinfei-callcenter.pages.dev/demo/admin/)（含 [H5 软电话](https://itxinfei-callcenter.pages.dev/demo/admin/softphone)）。

---

## 架构

```text
接入层   运营后台 admin-web（Vue3 + AntDesignVue + sip.js，3008）· 坐席端 agent · 大屏 screen · H5 软电话
话务层   Asterisk 22 LTS（PJSIP 信令 · AGI 控制 · AMI 事件 · AudioSocket 媒体 · 排队/录音/CDR）
链路层   itxinfei-callcenter-aster（AGI/AudioSocket/AMI 对接 · AI 会话 · 业务规则）· Python ASR/TTS
应用层   boot 单体(9010) 或 gateway(9000)+auth/upms/ops/aster/maxkb 拆分微服务
支撑层   Nacos 注册配置 · Redis · MyBatis-Flex · springdoc/knife4j · ShedLock · Spring Boot Admin · FastDFS/OSS
数据层   MySQL（itxinfei_callcenter 业务库 + itxinfei_callcenter_asterisk 话务库）· Asterisk realtime 表
```

<p align="center"><img src="docs/images/readme-architecture.jpg" alt="心飞呼叫架构图" width="92%"/></p>

<details>
<summary>展开：架构口径与端口说明</summary>

- **Asterisk 管通话**：信令、媒体、排队、录音、CDR；**aster 服务管链路**：AGI、AudioSocket、AMI、AI 会话与业务规则；**管理端管运营**：坐席、技能组、号码、路由、中继、外呼、话单、智能体。
- 提供两种部署形态：`itxinfei-callcenter-boot` 单体聚合启动（默认 9010，`-pl boot -am` 构建），或 gateway + 各微服务拆分（网关 9000）。`boot` 与 `aster` 本地默认都可能占用 9010，**单体与拆分模式不要同时启动**。
- 话务侧中间件端口：MySQL 3306、Redis 6379、Asterisk AMI 5038 / AGI 4573 / ARI 8092 / 媒体流 18091 / SIP 5060 UDP；应用侧：单体后端 9010、网关 9000、管理端 3008。
- 其余服务端口（2026-12-19 实测 `application.yml`）：auth 9001、upms-system 9002、upms-user 9003、upms-resource 9004、aster 9010、maxkb 9011、ops-admin 8868、ops-log 17000、ops-doc 18000；`platform-common` 为公共模块（其 `CallcenterApplication` 非独立端口服务）。

</details>

---

## 技术栈

| 层 | 选型（版本以 `pom.xml` / `package.json` 实测为准） |
| --- | --- |
| 管理端 | Vue 3.5.46 · Vite 8.4.1 · TypeScript ~6.0.3 · Ant Design Vue 4.2.6 · Pinia 4.1.0 · vue-router 5.6.0 · sip.js 0.21.2 · Axios · dayjs |
| 服务端 | JDK 25 · Spring Boot **4.0.10** · Spring Cloud（BOM 管理）· Spring Cloud Alibaba **2025.1.0.0** · Nacos 3.3.1 |
| 持久层 | **MyBatis-Flex 1.11.8**（`mybatis-flex-core` / `mybatis-flex-spring`，非 MyBatis-Plus）· MySQL 8.4 |
| 缓存 / 调度 | Redis 8.10.3 · ShedLock 7.10.1（分布式锁）· Spring Boot Admin 4.0.4 |
| 接口文档 | springdoc-openapi-starter-webmvc-ui + knife4j-openapi3-jakarta-spring-boot-starter |
| 话务 | Asterisk 22 LTS · PJSIP · AGI · AMI · AudioSocket · SIP（sip.js 软电话） |
| AI | 阿里云百炼（DASHSCOPE 兼容模式 + 实时语音 WebSocket）· MaxKB 知识库 · Python ASR/TTS 子服务（`itxinfei-callcenter-aster/src/main/python/`） |
| 存储 / 短信 | FastDFS 1.27.2 · 阿里云 OSS 3.18.3 · 七牛 OSS 7.19.0 · 阿里云短信 4.3.1 · easy-captcha 1.6.2 |
| 构建 / 部署 | Maven 多模块 · Jib 3.5.1 镜像 · PowerShell 脚本（`scripts/check-env.ps1` / `build.ps1` / `package.ps1`）· GitHub Actions（`ci.yml` / `verify.yml` / `deploy-cf-pages.yml`） |

<sub>版本取自根 `pom.xml` properties 与前端 `package.json`（2026-12-19 实测）；Asterisk、MySQL、Redis 运行版本以部署手册与现场环境为准。</sub>

---

## 启动

**前置环境**：JDK 25、Maven 3.9+、Node 24.16.0（根 `.nvmrc` 已固化）、MySQL 8.4.13、Redis 8.10.3；真实通话联调再准备 Asterisk 22 LTS 与 SIP 外线 / 终端。

**第 1 步：建库（重要：SQL 不入库）。** 整库 dump 与增量迁移脚本含初始账号、机构与客户端密钥，统一放在内网 Gitea；**公网克隆的仓库没有 `sql/` 目录，这是有意为之**——本机 `sql/` 目录被 `.gitignore` 忽略（`.gitignore` 第 212 行 `sql/`，`git ls-files sql/` 为 0），仅存在于内网 / 本地工作区。拿到脚本后按顺序执行，两个库各喂各的：

```powershell
# 业务库 itxinfei_callcenter：平台表（用户/角色/菜单/机构/客户端）+ AI 智能体 + 业务增量
mysql -uroot -p itxinfei_callcenter < sql/base/mysql_create_core.sql
mysql -uroot -p itxinfei_callcenter < sql/base/mysql_callcenter_agent.sql
mysql -uroot -p itxinfei_callcenter < sql/itxinfei-callcenter-db-call-center.sql
mysql -uroot -p itxinfei_callcenter < sql/itxinfei-callcenter-db-outbound-scheduler.sql
mysql -uroot -p itxinfei_callcenter < sql/itxinfei-callcenter-db-menu-pages-20261207.sql
# 话务库 itxinfei_callcenter_asterisk：Asterisk realtime 表 + CDR 时间列增量
mysql -uroot -p itxinfei_callcenter_asterisk < sql/base/mysql_asterisk.sql
mysql -uroot -p itxinfei_callcenter_asterisk < sql/itxinfei-callcenter-db-cdr-time-columns.sql
```

> 增量脚本按文件名前的日期先后执行。**最后一条别漏**：`itxinfei-callcenter-db-menu-pages-20261207.sql` 建页面级权限功能码（`ITXINFEI_CALLCENTER_PAGE_*`），前端菜单叶按这套编码做显示判据，缺了它管理端侧栏会几乎全空（页面仍可直接 URL 打开）；脚本幂等，启动日志的「页面权限功能码自检」会明确报缺失。

**第 2 步：构建并启动后端（单体模式）。**

```powershell
.\scripts\check-env.ps1
mvn -B -pl itxinfei-callcenter-boot -am -DskipTests package
java -jar .\itxinfei-callcenter-boot\target\itxinfei-callcenter-boot-exec.jar
# http://127.0.0.1:9010
```

2026-12-19 本机根工程 `mvn -DskipTests compile` **EXIT=0**（MyBatis-Flex 注解处理器正常运行）。也可在 IDE 运行 `BootStartApplication`；拆分微服务模式则分别启动 gateway / auth / upms / ops / aster / maxkb。

**第 3 步（可选）：配置大模型。** 不填 `DASHSCOPE_API_KEY` 也能直接起，日志会写明跳过多少个 AI 自动配置；填了重启即自动装载，业务代码不用改。四个变量见 [`.env.example`](.env.example)：

```powershell
DASHSCOPE_API_KEY=                # 百炼 API Key，留空即关闭 AI
DASHSCOPE_BASE_URL=               # 只填域名，如 https://llm-<空间ID>.cn-beijing.maas.aliyuncs.com
DASHSCOPE_COMPLETIONS_PATH=      # /compatible-mode/v1/chat/completions
DASHSCOPE_WS_URL=                 # 实时语音 WebSocket，留空走官方，专属网关填 wss://<域名>/api-ws/v1/realtime
```

配好后可用 `GET /itxinfei-callcenter-aster/model/ai-status?probe=true` 真实调一次模型；实时语音路径只认 `/api-ws/v1/realtime`，8kHz PCM（电话采样率）可直通识别。

**第 4 步：启动管理端。**

```powershell
cd itxinfei-callcenter-admin-web
npm ci
npm run dev        # http://localhost:3008
```

**第 5 步：打包交付。**

```powershell
.\scripts\build.ps1
.\scripts\package.ps1   # 产出 release/itxinfei-callcenter-*.zip
```

**端口与中间件**：MySQL 3306、Redis 6379、Asterisk AMI 5038 / AGI 4573 / ARI 8092 / 媒体流 18091 / SIP 5060 UDP；应用侧单体后端 9010、网关 9000、管理端 3008。环境变量清单见 [`.env.example`](.env.example)。

**只想看界面、不起后端：** 直接访问[在线演示](https://itxinfei-callcenter.pages.dev/demo/admin/)，入口访问码 `itxinfei`（Cloudflare 与 GitHub Pages 一致），后台与软电话均为 `admin / 123456` 已预填，直接点「登录」即可（静态演示不校验密码），写操作只在前端模拟。

> 以上步骤依据 `pom.xml`、各服务 `application.yml`、`scripts/`、`.env.example`、`sql/` 与旧版 README 整理；公网克隆缺少 `sql/` 与 Asterisk 环境，完整启动请以本机日志与 `docs/19-账号与密码总表.md` 为准。

---

## 文档与资源

| 内容 | 位置 |
| --- | --- |
| 在线演示（后台 / 坐席 / 大屏 / 软电话） | [`docs/demo/`](docs/demo/)（后台 [`softphone.html`](docs/demo/admin/softphone.html)） |
| 界面截图（46 张多宽度实拍） | [`docs/screenshots/`](docs/screenshots/) |
| 架构图 / AI 降级与配置图 | [`docs/images/readme-architecture.jpg`](docs/images/readme-architecture.jpg) · [`ai-degrade-agent.png`](docs/images/ai-degrade-agent.png) · [`ai-degrade-model.png`](docs/images/ai-degrade-model.png) · [`ai-configured-agent.png`](docs/images/ai-configured-agent.png) |
| 文档索引与完成度总表 | [`docs/00-文档索引与完成度总表.md`](docs/00-文档索引与完成度总表.md) |
| 测试账号 / 账号密码总表 | `docs/18-测试账号与人工测试手册.md` · [`docs/19-账号与密码总表.md`](docs/19-账号与密码总表.md) |
| Boot4 升级验收 / 压测基线 / 生产就绪评估 | `docs/44-Boot4升级验收清单-2026-11-28.md` · [`docs/54-L6并发压测基线与88故障记录-2026-12-05.md`](docs/54-L6并发压测基线与88故障记录-2026-12-05.md) · `docs/60-全量功能测试与生产就绪评估-2026-12-11.md` |
| 环境变量清单 | [`.env.example`](.env.example) |
| 构建 / 检查 / 打包脚本 | [`scripts/check-env.ps1`](scripts/check-env.ps1) · [`scripts/build.ps1`](scripts/build.ps1) · [`scripts/package.ps1`](scripts/package.ps1) |
| 前端工程 | [`itxinfei-callcenter-admin-web/`](itxinfei-callcenter-admin-web/) |
| 话务 / AI 子服务 | `itxinfei-callcenter-aster/src/main/python/`（ASR/TTS，含独立 Dockerfile） |
| 桌面软电话资料 | `docs/MicroSIP-3.23.6/`（MicroSIP 安装与真机验收，见 `docs/58-MicroSIP真机验收方案.md`） |
| 开源协议 | [`LICENSE`](LICENSE)（AGPL-3.0；上游衍生声明见 [`NOTICE`](NOTICE)） |
| 个人主页二维码 | [`wechat-qr.jpg`](wechat-qr.jpg) |
| 英文 README | [`README.en.md`](README.en.md) |

> `docs/` 下另有 00–64 编号文档覆盖需求审查、RuoYi 迁移、呼叫控制 API、录音链路、质检打分、Webhook 验收、仿真链路与代码审计，建议从 `00-文档索引与完成度总表.md` 进入。

---

- [39-呼叫控制API-2026-11-25.md](docs/39-呼叫控制API-2026-11-25.md)

## 边界

诚实说清楚，免得你踩坑：

- **当前为 v1.0.9 alpha，不是生产就绪成品**：仓库文档进度表显示，话务资源、AI 智能体、多租户平台与管理端已跑通（🟢）；**呼入链路与外呼任务代码完成但待真实运营商外线验收（🟡）**；坐席工作台 WebRTC、统计报表与 IVR 可视化编排仍在规划中（🔵）。外呼调度真实外线、AMI 实时状态、呼入路由外线与坐席工作台是 P0 路线图，见旧版 README 与 `docs/` 路线文档。
- **SQL 整库脚本不入库**：`sql/` 被 `.gitignore` 忽略（公网克隆无此目录），整库 dump 与初始账号 / 密钥在内网 Gitea；没有 SQL 无法完整初始化业务库与话务库，本机 `sql/` 仅为增量演进脚本。
- **通话能力依赖外部环境**：真实呼入呼出、排队、录音、CDR 与浏览器软电话双向音频需要 Asterisk 22、SIP 中继 / 外线与终端；本地无 Asterisk 时只能启动管理与业务骨架，通话相关功能不可用。Asterisk 部署与运营商线路需自行准备，仓库仅含 Python ASR/TTS 子服务的 Dockerfile，无全量 docker-compose 编排。
- **AI 为可选增强**：缺百炼 Key 时降级为规则匹配；MaxKB 知识库、实时语音与 Python ASR/TTS 需额外服务与凭据，未配置时相关页面给出引导但不代表 AI 能力可用。
- **验证范围有限**：26 项多租户隔离回归、L6 压测基线与生产就绪评估见 `docs/54`、`docs/60` 等文档，本轮未重跑；未做独立安全审计，接真实号码、语音与客户数据前需自行完成安全、合规、备份与容量评估。
- **上游许可与版权**：本仓衍生自 Apache-2.0 的上游 SmartCall 与 openCallHub，衍生部分与新增部分整体以 **AGPL-3.0** 发布（见 [`LICENSE`](LICENSE)）；上游版权声明按 Apache-2.0 第 4 条保留在 [`NOTICE`](NOTICE)，分发时须一并保留。商用前请自行确认上游依赖与第三方组件的授权范围。
- **截图与演示口径**：`docs/screenshots/` 为 2026-12 静态演示 / 实拍整理，`docs/demo/` 为 mock 数据，均非 192.168.20.88 运行环境；演示站不连真实 Asterisk 与后端。
- **多服务端口与启动形态**：单体 boot（9010）与拆分微服务（网关 9000 等）是两种形态，`boot` 与 `aster` 默认端口可能重叠，不要同时启动；12 个启动类对应不同模块，按需启动。

---

## 开源版与商业交付

本仓源码以 **AGPL-3.0** 协议开源（见 [`LICENSE`](LICENSE)）：可自由学习、修改与自用；**修改后通过网络向第三方提供服务，须按 AGPL 公开对应源码**。上游 SmartCall / openCallHub 的 Apache-2.0 声明见 [`NOTICE`](NOTICE)。需要闭源商用或私有化交付的，走下方商业授权。

| 项目 | 开源版（本仓库） | 商业交付（按需） |
| --- | --- | --- |
| 管理后台 | Vue3 + AntDesignVue 源码 + 静态 demo | 品牌化、坐席 / 大屏 / 软电话端定制 |
| 话务链路 | Asterisk 对接代码与文档（需自备 PBX / 外线） | Asterisk 22 部署、SIP 中继与运营商外线联调验收 |
| AI 能力 | 百炼 / MaxKB / ASR-TTS 接入代码（需自备 Key 与服务） | 智能体、实时语音、知识库与质检打分落地 |
| 多租户 | 租户隔离与回归测试 | 多租户运营、配额计费与平台审计定制 |
| 部署 | 本地分步启动脚本 | MySQL / Redis / Asterisk / Python 服务编排与 Nginx 部署 |
| 运维 | 自行维护 | 外线验收、压测、监控、备份与按年维护 |

常见合作方式：私有化部署、呼叫中心外线与 Asterisk 联调、AI 智能体定制、多租户运营台交付与按年维护。报价按模块、外线数量与 AI 接入范围算，不按仓库算；咨询写明「callcenter 商业咨询」，说清坐席规模、是否已有 Asterisk / 中继与 AI 需求，我按此出方案与报价。

## 授权与联系

本项目基于 [GNU AGPL v3.0](LICENSE) 开源；上游 SmartCall / openCallHub 的 Apache-2.0 版权与许可声明按该协议第 4 条保留于 [NOTICE](NOTICE)。闭源商用与私有化交付需取得商业授权。

- 邮箱：[itxinfei@gmail.com](mailto:itxinfei@gmail.com)
- QQ：747011882 · QQ 群：[661543188](https://qm.qq.com/cgi-bin/qm/qr?k=gNgch-wCkfUu-QbI7DZSudrax2BN7vY0)
- 个人主页：[https://itxinfei.github.io](https://itxinfei.github.io)（扫码访问）

<p align="center"><img src="wechat-qr.jpg" alt="心飞为你飞 个人主页二维码" width="150"/></p>

- Gitee：[gitee.com/itxinfei/itxinfei-callcenter](https://gitee.com/itxinfei/itxinfei-callcenter)
- GitHub：[github.com/itxinfei/itxinfei-callcenter](https://github.com/itxinfei/itxinfei-callcenter)

---

## FAQ

**公网克隆后为什么没有 `sql/` 目录？**
`sql/` 被 `.gitignore` 忽略（`.gitignore` 第 212 行），整库 dump 与含初始账号 / 密钥的脚本在内网 Gitea 维护；公网仓库只保留增量脚本的本地工作副本说明，完整初始化需获取内网 SQL 并按「启动」中的顺序导入两个库。

**不起 Asterisk 能运行吗？**
可以启动管理端与业务骨架（boot 单体 + MySQL / Redis），但 SIP 注册、呼入呼出、排队、录音、CDR 与软电话媒体流依赖 Asterisk 22；无 PBX 时通话相关接口与页面不可用，属预期现象。

**必须配置大模型 Key 吗？**
不需要。`DASHSCOPE_API_KEY` 留空时启动会跳过 AI 自动配置并退化为规则匹配，管理端智能体 / 模型页会显示配置引导；配置后重启自动装载，业务代码无需改动。

**9010、9000、3008 分别是什么？**
9010 是 boot 单体后端（`itxinfei-callcenter-boot-exec.jar`），9000 是拆分形态的 Spring Cloud Gateway，3008 是管理端 Vite dev 服务；其余微服务端口见「架构」展开表。单体与拆分模式不要同时启动。

**H5 软电话怎么用？**
在线演示可直接打开 [`/demo/admin/softphone`](https://itxinfei-callcenter.pages.dev/demo/admin/softphone)（静态 mock）；本地开发在 `itxinfei-callcenter-admin-web` 的软电话路由用 sip.js 拉取接入配置、注册分机并授权麦克风。桌面软电话（MicroSIP）真机验收见 `docs/MicroSIP-3.23.6/` 与 `docs/58-MicroSIP真机验收方案.md`。

**这套系统现在能直接用于生产呼叫中心吗？**
当前为 v1.0.9 alpha：话务资源、AI、多租户与管理端已跑通，但外呼 / 呼入的真实运营商外线验收、坐席工作台 WebRTC、报表与 IVR 编排仍在推进（见「边界」与 `docs/60-全量功能测试与生产就绪评估-2026-12-11.md`）。生产使用前需完成外线验收、安全审计、压测与备份方案。

**许可和上游是什么关系？**
本仓衍生部分整体为 AGPL-3.0，上游 SmartCall 与 openCallHub 原为 Apache-2.0。改 AGPL 是防止拿本仓源码做闭源 SaaS 而不回馈；上游声明按要求保留在 NOTICE 里，不违反原许可。内网自用、二次开发都不受影响，只有对外提供网络服务且改动过源码时才需公开改动部分。

**为什么有 12 个启动类？**
工程同时提供单体聚合（boot）与微服务拆分（gateway / auth / upms / ops / aster / maxkb）两种形态，`*Application.java` 分布在各模块；按需启动，不必全部运行。

---

## 参与贡献

Issue 与 PR 都欢迎，方向先在 Issue 里聊清楚再动手。主分支统一为 `master`（不使用 `main`）；提交信息遵循 Conventional Commits（`type(scope): 中文简述`）。后端改动后在根目录执行 `mvn -DskipTests clean compile`（或按模块 `mvn -pl <module> -am package`），前端改动在 `itxinfei-callcenter-admin-web` 执行 `npm run build`；仓库含 `ci.yml`、`verify.yml` 与 `deploy-cf-pages.yml` 三个工作流。详见 [`CONTRIBUTING.md`](CONTRIBUTING.md)。

---

<p align="center"><sub>心飞呼叫 · JDK 25 · Spring Boot 4.0.10 · MyBatis-Flex 1.11.8 · Asterisk 22 LTS · AGPL-3.0 · v1.0.9 alpha</sub></p>
