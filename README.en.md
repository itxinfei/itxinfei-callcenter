> 说明：本文含内网环境地址，仅作演示 / 联调参考。

<div align="center">
  <a href="https://gitee.com/itxinfei/itxinfei-callcenter">
    <img src="docs/brand/banner.png" alt="Xinfei Call Center · ITXINFEI CALL CENTER" width="100%"/>
  </a>

  <h1>Xinfei Call Center · Open-source AI Contact Center</h1>
  <p><strong>Asterisk 22 kernel · one call leg for AI and human agents · multi-tenant operations console · single repo, single package</strong></p>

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
    <a href="https://itxinfei.github.io/itxinfei-callcenter/"><b>🌐 Website</b></a> ·
    <a href="https://itxinfei.github.io/itxinfei-callcenter/demo/admin/"><b>🖥 Admin demo</b></a> ·
    <a href="https://itxinfei.github.io/itxinfei-callcenter/demo/admin/softphone"><b>📞 H5 softphone</b></a>
    <br/>
    <b>Cloudflare</b>　
    <a href="https://itxinfei-callcenter.pages.dev/"><b>🌐 Website</b></a> ·
    <a href="https://itxinfei-callcenter.pages.dev/demo/admin/"><b>🖥 Admin demo</b></a> ·
    <a href="https://itxinfei-callcenter.pages.dev/demo/admin/softphone"><b>📞 H5 softphone</b></a>
  </p>

  <p align="center"><b>English</b> · <a href="README.md">简体中文</a></p>

  <p align="center"><sub>The demos use static mock data and do not connect to a real Asterisk or backend; access code <code>itxinfei</code> (identical on Cloudflare and GitHub Pages), admin and softphone accounts are prefilled as <code>admin / 123456</code> — just click “Sign in”. Full telephony needs MySQL / Redis / Asterisk 22 per “Quick start”. Current status is <b>v1.0.9 alpha</b>: outbound/inbound carrier-line acceptance and the agent workbench are still in progress (see <a href="#boundaries">Boundaries</a>).</sub></p>
</div>

---

## Overview

A phone call arrives, gets routed to an AI agent or a human agent, gets billed, and stays inside its own tenant — all in one project that compiles, packages and keeps evolving. Xinfei Call Center puts an **Asterisk 22 telephony kernel**, **AI agents** and a **human-agent operations console** into the same call leg: PJSIP signalling, AGI control, AudioSocket media and AMI events perform inbound, outbound, queueing, recording and CDR inside the PBX rather than being simulated in the application layer.

The console (Vue 3 + Ant Design Vue + sip.js) provides agents, skill groups, number pools, trunks, routes, outbound tasks, CDR, AI agents and multi-tenant operations.

| You care about | How it is solved |
| --- | --- |
| AI bots and human agents in two systems; transfer drops the call | AI and humans share one call leg; escalation swaps who answers, not the system |
| One shared instance leaks data and CDR across tenants | Tenant isolation, enable/disable, quotas, scoped tokens and platform audit; 26 isolation regressions recorded in `docs/` |
| No LLM key, no startup | Startup detects vendors and skips AI auto-config when the key is missing, degrading to rule matching |
| Legacy contact center stacks stuck on old Asterisk | Asterisk 22 LTS kernel, single-repo single-package delivery, compiles and packages |
| Frankenstein UI, unreadable at narrow widths | Design tokens live in [`DESIGN.md`](DESIGN.md); tables collapse to cards at 390px |

> This is a **learning and secondary-development AI contact center (alpha)**, not a commercial product accepted on real carrier lines. The online demo is static mock data; real calls need Asterisk and SIP trunks — see [Boundaries](#boundaries).

### Three main lines

```text
Call line     SIP endpoint / browser softphone (sip.js) → Asterisk 22 (PJSIP / AGI / AMI / AudioSocket)
              → itxinfei-callcenter-aster (leg control · AI session · business rules) → CDR / recording / billing → agent workbench
Ops line      admin-web (3008) → boot monolith (9010) → agents / skills / queues / number pools / trunks / DIDs / routing / outbound / CDR / agents(AI) / multi-tenant
Engineering   11 root Maven modules (api/auth/gateway/upms/ops/platform-common/platform-auth/common/boot/aster/maxkb)
              + admin-web frontend + scripts + sql/ (gitignored) + aster/src/main/python (ASR/TTS)
```

Module responsibilities and call relations are mapped above; real inbound/outbound media and live AI voice need Asterisk, carrier lines and an LLM key, and have not been verified end-to-end this round.

---

## Key numbers

| Metric | Value | Notes |
| --- | --- | --- |
| Root Maven modules | **11** | `<module>` count in root `pom.xml` (measured 2026-12-19) |
| Boot classes | **12** | boot monolith plus gateway / auth / upms services / ops services / aster / maxkb / platform |
| Java files | **1546** | excluding `target/`, measured 2026-12-19 |
| Controllers / Mappers | **74 / 102** | `*Controller.java` / `*Mapper.java`; persistence is MyBatis-Flex |
| Frontend | **1 project, 67 `.vue`** | `itxinfei-callcenter-admin-web`, Ant Design Vue + sip.js, dev port 3008 |
| Online demo ends | **4** | admin, agent, screen, static assets; admin includes the H5 softphone page |
| Ports | monolith **9010** · gateway **9000** · frontend **3008** | other services 9001/9002/9003/9004/9011/8868/17000/18000 |
| Screenshots | **46** | `docs/screenshots/`, multiple widths (1024/1440/2560/390) |
| Baseline | **Boot 4.0.10 / JDK 25** | MyBatis-Flex 1.11.8 · Spring Cloud Alibaba 2025.1.0.0 · Nacos 3.3.1 · Vue 3.5.46 |
| Build check | **compile passes** | `mvn -DskipTests compile` EXIT=0 on this machine, 2026-12-19 |

<sub>Numbers come from repository sources, `pom.xml`, `package.json` and local build statistics; they describe project structure, not performance benchmarks.</sub>

---

## Why choose it

| Difference | What you get |
| --- | --- |
| **Full Asterisk chain** | PJSIP signalling, AGI control, AudioSocket media, AMI events; inbound/outbound/queue/recording/CDR done in the PBX |
| **AI and humans on one leg** | AI agents (model, voice, prompts, VAD, live session, barge-in, silence, hang-up) share the call leg with human agents; MaxKB knowledge base and Bailian real-time voice supported |
| **Multi-tenant console** | Tenant isolation, enable/disable, quotas, scoped tokens, platform audit; 26 isolation regressions recorded |
| **AI degrades gracefully** | Starts without `DASHSCOPE_API_KEY`; missing key auto-skips AI config and falls back to rule matching, with guidance in the config page |
| **Complete outbound and telephony ops** | Agents, skill groups, queues, number pools, trunks, DIDs, routes, audio files, schedules, outbound tasks (import dedupe / concurrency / time window / recall), DNC list, webhooks, SLA reports |
| **Frontend engineering** | Vue 3.5 + Vite 8 + TypeScript 6 + Ant Design Vue 4.2.6 + Pinia + sip.js, 67 `.vue`, H5 softphone and 390px adaptation |
| **Docs and acceptance** | `docs/` numbered 00–64 covering acceptance, account manuals, Boot4 migration, load baseline, simulation chain, production-readiness review, code audit |
| **Single repo, single package** | Backend, console, deployment scripts, load-test tools and acceptance docs in one repo; `scripts/package.ps1` produces a release zip |

<details>
<summary>Expand: module map and frontend detail</summary>

| Module | Responsibility |
| --- | --- |
| `itxinfei-callcenter-boot` | Monolithic bootstrap (`BootStartApplication`, default 9010, build with `-pl boot -am`) |
| `itxinfei-callcenter-gateway` | Spring Cloud Gateway (9000, split form) |
| `itxinfei-callcenter-auth` / `itxinfei-callcenter-platform-auth` | Authentication and platform authorization |
| `itxinfei-callcenter-upms` | Users / systems / resources (system 9002, user 9003, resource 9004) |
| `itxinfei-callcenter-ops` | Operations: admin(8868), doc(18000), log(17000) |
| `itxinfei-callcenter-aster` | Asterisk leg and AI sessions (9010/9011), includes Python ASR/TTS sub-services |
| `itxinfei-callcenter-maxkb` | MaxKB knowledge base integration (9011) |
| `itxinfei-callcenter-api` / `-common` / `-platform-common` | External API, shared components, platform models |

| Directory | Tech stack | Notes |
| --- | --- | --- |
| `itxinfei-callcenter-admin-web` | Vue 3.5.46 · Vite 8.4.1 · TypeScript 6.0.3 · Ant Design Vue 4.2.6 · Pinia 4.1.0 · vue-router 5.6.0 · sip.js 0.21.2 · Axios · dayjs | Admin console + H5 softphone, `npm run dev` (3008) |

</details>

---

## Interface

> ⚠️ The images below are mock screenshots of the repository's static demo site `docs/demo/` (organized 2026-12, shot at multiple widths). They are front-end fake data, **not connected to a real Asterisk/backend and not the 192.168.20.88 runtime**; real CDR, outbound and recordings require a deployed backend and Asterisk. All 46 images: [`docs/screenshots/`](docs/screenshots/).

<table>
<tr>
<td align="center" width="33%">
  <img src="docs/screenshots/outbound-task-1440.png" alt="Outbound task" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>Outbound task</b> · configuration, import, concurrency and time window</sub>
</td>
<td align="center" width="33%">
  <img src="docs/screenshots/cdr-turns-1440.png" alt="CDR" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>Call detail records</b> · bills and turns</sub>
</td>
<td align="center" width="33%">
  <img src="docs/screenshots/report-ai-share-1440.png" alt="AI report" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>AI call report</b> · human/machine share</sub>
</td>
</tr>
<tr>
<td align="center" width="33%">
  <img src="docs/screenshots/sla-report-1440.png" alt="SLA report" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>SLA report</b> · agent hours and service level</sub>
</td>
<td align="center" width="33%">
  <img src="docs/screenshots/webhook-list-1440.png" alt="Webhook" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>Webhook subscriptions</b> · event callbacks and logs</sub>
</td>
<td align="center" width="33%">
  <img src="docs/screenshots/dnc-list-1440.png" alt="DNC" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>DNC blacklist</b> · number and prefix checks</sub>
</td>
</tr>
</table>

Live interfaces: [online demo](https://itxinfei-callcenter.pages.dev/demo/admin/) (including the [H5 softphone](https://itxinfei-callcenter.pages.dev/demo/admin/softphone)).

---

## Architecture

```text
Access    Admin console admin-web (Vue3 + AntDesignVue + sip.js, 3008) · agent console · big screen · H5 softphone
Telephony Asterisk 22 LTS (PJSIP signalling · AGI control · AMI events · AudioSocket media · queue/recording/CDR)
Leg       itxinfei-callcenter-aster (AGI/AudioSocket/AMI integration · AI session · business rules) · Python ASR/TTS
App       boot monolith (9010) OR gateway (9000) + auth/upms/ops/aster/maxkb microservices
Support   Nacos registry/config · Redis · MyBatis-Flex · springdoc/knife4j · ShedLock · Spring Boot Admin · FastDFS/OSS
Data      MySQL (itxinfei_callcenter business DB + itxinfei_callcenter_asterisk telephony DB) · Asterisk realtime tables
```

<p align="center"><img src="docs/images/readme-architecture.jpg" alt="Architecture diagram" width="92%"/></p>

<details>
<summary>Expand: deployment forms and ports</summary>

- **Asterisk owns the call**, the aster service owns the leg (AGI, AudioSocket, AMI, AI session, business rules), the console owns operations.
- Two deployment forms: `itxinfei-callcenter-boot` monolith (default 9010, build with `-pl boot -am`) or gateway + microservices (gateway 9000). Both may bind 9010 locally — **do not run monolith and split mode at the same time**.
- Telephony middleware ports: MySQL 3306, Redis 6379, Asterisk AMI 5038 / AGI 4573 / ARI 8092 / RTP 18091 / SIP 5060 UDP. Application ports: monolith backend 9010, gateway 9000, console 3008.
- Other service ports (measured from `application.yml` on 2026-12-19): auth 9001, upms-system 9002, upms-user 9003, upms-resource 9004, aster 9010, maxkb 9011, ops-admin 8868, ops-log 17000, ops-doc 18000; `platform-common` is a shared module, not a standalone port.

</details>

---

## Tech stack

| Layer | Selection (versions measured from `pom.xml` / `package.json`) |
| --- | --- |
| Console | Vue 3.5.46 · Vite 8.4.1 · TypeScript ~6.0.3 · Ant Design Vue 4.2.6 · Pinia 4.1.0 · vue-router 5.6.0 · sip.js 0.21.2 · Axios · dayjs |
| Server | JDK 25 · Spring Boot **4.0.10** · Spring Cloud (BOM) · Spring Cloud Alibaba **2025.1.0.0** · Nacos 3.3.1 |
| Persistence | **MyBatis-Flex 1.11.8** (`mybatis-flex-core` / `mybatis-flex-spring`, not MyBatis-Plus) · MySQL 8.4 |
| Cache / scheduling | Redis 8.10.3 · ShedLock 7.10.1 · Spring Boot Admin 4.0.4 |
| API docs | springdoc-openapi-starter-webmvc-ui + knife4j-openapi3-jakarta-spring-boot-starter |
| Telephony | Asterisk 22 LTS · PJSIP · AGI · AMI · AudioSocket · SIP (sip.js softphone) |
| AI | Alibaba Bailian (DASHSCOPE-compatible + realtime voice WebSocket) · MaxKB knowledge base · Python ASR/TTS (`itxinfei-callcenter-aster/src/main/python/`) |
| Storage / SMS | FastDFS 1.27.2 · Aliyun OSS 3.18.3 · Qiniu OSS 7.19.0 · Aliyun SMS 4.3.1 · easy-captcha 1.6.2 |
| Build / deploy | Maven multi-module · Jib 3.5.1 · PowerShell scripts (`check-env.ps1` / `build.ps1` / `package.ps1`) · GitHub Actions (`ci.yml` / `verify.yml` / `deploy-cf-pages.yml`) |

---

## Quick start

**Prerequisites**: JDK 25, Maven 3.9+, Node 24.16.0 (pinned by the root `.nvmrc`), MySQL 8.4.13, Redis 8.10.3; real call testing additionally needs Asterisk 22 LTS and a SIP trunk or endpoint.

**Step 1 — create databases (important: SQL is not in the repo).** Full dumps and incremental migrations with seed accounts, organizations and client secrets live on the internal Gitea. **A public clone has no `sql/` directory by design** — the local `sql/` is gitignored (`.gitignore` line 212, `git ls-files sql/` returns nothing) and only exists internally/locally. Apply the scripts in order, each database with its own set:

```powershell
# Business DB itxinfei_callcenter: platform tables (users/roles/menus/orgs/clients) + AI agents + business deltas
mysql -uroot -p itxinfei_callcenter < sql/base/mysql_create_core.sql
mysql -uroot -p itxinfei_callcenter < sql/base/mysql_callcenter_agent.sql
mysql -uroot -p itxinfei_callcenter < sql/itxinfei-callcenter-db-call-center.sql
mysql -uroot -p itxinfei_callcenter < sql/itxinfei-callcenter-db-outbound-scheduler.sql
mysql -uroot -p itxinfei_callcenter < sql/itxinfei-callcenter-db-menu-pages-20261207.sql
# Telephony DB itxinfei_callcenter_asterisk: Asterisk realtime tables + CDR time columns
mysql -uroot -p itxinfei_callcenter_asterisk < sql/base/mysql_asterisk.sql
mysql -uroot -p itxinfei_callcenter_asterisk < sql/itxinfei-callcenter-db-cdr-time-columns.sql
```

> Run delta scripts in date order. **Do not skip the last one**: `itxinfei-callcenter-db-menu-pages-20261207.sql` creates the page-level permission codes (`ITXINFEI_CALLCENTER_PAGE_*`) that the frontend uses to decide menu leaf visibility; without it the admin sidebar is almost empty (pages are still reachable by URL). The script is idempotent and the startup log reports missing codes explicitly.

**Step 2 — build and run the backend (monolith mode).**

```powershell
.\scripts\check-env.ps1
mvn -B -pl itxinfei-callcenter-boot -am -DskipTests package
java -jar .\itxinfei-callcenter-boot\target\itxinfei-callcenter-boot-exec.jar
# http://127.0.0.1:9010
```

Root `mvn -DskipTests compile` returned **EXIT=0** on this machine (2026-12-19). You can also run `BootStartApplication` from your IDE; in split mode start gateway / auth / upms / ops / aster / maxkb separately.

**Step 3 (optional) — configure the LLM.** It starts fine without `DASHSCOPE_API_KEY`; the log states how many AI auto-configs were skipped, and once provided they load on restart with no business-code change. Variables are documented in [`.env.example`](.env.example):

```powershell
DASHSCOPE_API_KEY=                # Bailian API key; leave empty to disable AI
DASHSCOPE_BASE_URL=               # domain only, e.g. https://llm-<workspace>.cn-beijing.maas.aliyuncs.com
DASHSCOPE_COMPLETIONS_PATH=      # /compatible-mode/v1/chat/completions
DASHSCOPE_WS_URL=                 # realtime voice WebSocket; empty for official, dedicated gateway wss://<domain>/api-ws/v1/realtime
```

Use `GET /itxinfei-callcenter-aster/model/ai-status?probe=true` to make a real model call after configuration. The realtime voice path accepts `/api-ws/v1/realtime`; 8 kHz PCM (telephony rate) can be fed directly to recognition.

**Step 4 — run the console.**

```powershell
cd itxinfei-callcenter-admin-web
npm ci
npm run dev        # http://localhost:3008
```

**Step 5 — package for delivery.**

```powershell
.\scripts\build.ps1
.\scripts\package.ps1   # produces release/itxinfei-callcenter-*.zip
```

**Want the UI without a backend?** Open the [online demo](https://itxinfei-callcenter.pages.dev/demo/admin/), access code `itxinfei`; admin and softphone are prefilled `admin / 123456` — click “Sign in” (static demo does not validate the password; writes are simulated in the browser).

---

## Docs and resources

| Content | Location |
| --- | --- |
| Online demo (admin / agent / screen / softphone) | [`docs/demo/`](docs/demo/) (softphone: [`softphone.html`](docs/demo/admin/softphone.html)) |
| Interface screenshots (46, multiple widths) | [`docs/screenshots/`](docs/screenshots/) |
| Architecture / AI degradation diagrams | [`docs/images/readme-architecture.jpg`](docs/images/readme-architecture.jpg) · [`ai-degrade-agent.png`](docs/images/ai-degrade-agent.png) · [`ai-degrade-model.png`](docs/images/ai-degrade-model.png) · [`ai-configured-agent.png`](docs/images/ai-configured-agent.png) |
| Document index and completion table | `docs/00-文档索引与完成度总表.md` |
| Test accounts / credentials | `docs/18-测试账号与人工测试手册.md` · `docs/19-账号与密码总表.md` |
| Boot4 acceptance / load baseline / production readiness | `docs/44-Boot4升级验收清单-2026-11-28.md` · [`docs/54-L6并发压测基线与88故障记录-2026-12-05.md`](docs/54-L6并发压测基线与88故障记录-2026-12-05.md) · `docs/60-全量功能测试与生产就绪评估-2026-12-11.md` |
| Environment variables | [`.env.example`](.env.example) |
| Build / check / package scripts | [`scripts/check-env.ps1`](scripts/check-env.ps1) · [`scripts/build.ps1`](scripts/build.ps1) · [`scripts/package.ps1`](scripts/package.ps1) |
| Frontend project | [`itxinfei-callcenter-admin-web/`](itxinfei-callcenter-admin-web/) |
| Telephony / AI sub-services | `itxinfei-callcenter-aster/src/main/python/` (ASR/TTS, own Dockerfile) |
| Desktop softphone materials | `docs/MicroSIP-3.23.6/` (see `docs/58-MicroSIP真机验收方案.md`) |
| License | [`LICENSE`](LICENSE) (AGPL-3.0; upstream notices in [`NOTICE`](NOTICE)) |
| Chinese README | [`README.md`](README.md) |

---

## Boundaries

Stated plainly so you don't step on them:

- **v1.0.9 alpha, not production-ready**: telephony resources, AI agents, the multi-tenant platform and the console work (🟢); **the inbound chain and outbound tasks are coded but await acceptance on real carrier lines (🟡)**; agent-workbench WebRTC, statistical reports and visual IVR orchestration are still planned (🔵). See the older README and roadmap docs under `docs/`.
- **SQL dumps are not published**: `sql/` is gitignored, so a public clone has no such directory; full dumps and seed accounts/keys stay on the internal Gitea. Without SQL you cannot fully initialize the business and telephony databases.
- **Calls depend on external environment**: real inbound/outbound, queueing, recording, CDR and bidirectional softphone audio need Asterisk 22, a SIP trunk or lines and endpoints. Without a PBX you can start the management and business skeleton, but call-related features are unavailable. Asterisk deployment and carrier lines are your responsibility; the repo ships only a Dockerfile for the Python ASR/TTS sub-service, no full docker-compose orchestration.
- **AI is an optional enhancement**: without a Bailian key it degrades to rule matching; MaxKB, realtime voice and Python ASR/TTS need extra services and credentials — pages show guidance but that does not mean the AI capability works.
- **Verification scope is limited**: the 26 tenant-isolation regressions, L6 load baseline and production-readiness review exist in `docs/54`, `docs/60` etc. and were not re-run this round; no independent security audit was performed. Before connecting real numbers, voice and customer data, complete your own security, compliance, backup and capacity assessment.
- **Upstream licensing**: this repo is derived from Apache-2.0 upstream projects SmartCall and openCallHub; the derived and added parts are released as a whole under **AGPL-3.0** (see [`LICENSE`](LICENSE)). Upstream copyright notices are retained in [`NOTICE`](NOTICE) as required by Apache-2.0 section 4, and must be kept when redistributing. Confirm the license scope of upstream and third-party dependencies before commercial use.
- **Screenshots and demo scope**: `docs/screenshots/` are static demo/capture material organized in 2026-12; `docs/demo/` is mock data; neither reflects the 192.168.20.88 runtime, and the demo site does not connect to a real Asterisk or backend.
- **Multiple service ports and two startup forms**: monolith boot (9010) and split microservices (gateway 9000 etc.) are alternatives; `boot` and `aster` may overlap on their default ports — never start both. The 12 boot classes belong to different modules; start what you need.

## Open-source edition and commercial delivery

The source is open under **AGPL-3.0** (see [`LICENSE`](LICENSE)) — free to learn, modify and self-host; **if you modify it and offer it to third parties over a network, you must publish the corresponding source under AGPL**. Upstream SmartCall / openCallHub Apache-2.0 notices are in [`NOTICE`](NOTICE). Closed-source commercial use or private delivery requires a commercial license. There is **no ready-made commercial plan document** in the repository yet (`docs/paid/` is empty); if you need carrier-line integration, Asterisk deployment, AI / MaxKB integration, multi-tenant operations or private delivery on top of this repo, contact us by email.

| Item | Open-source edition | Commercial delivery (on demand) |
| --- | --- | --- |
| Admin console | Vue3 + AntDesignVue sources + static demo | Branding, custom agent / screen / softphone consoles |
| Telephony leg | Asterisk integration code and docs (your own PBX / lines) | Asterisk 22 deployment, SIP trunk and carrier-line acceptance |
| AI capability | Bailian / MaxKB / ASR-TTS integration code (your own keys and services) | Agent setup, realtime voice, knowledge base, quality scoring |
| Multi-tenant | Isolation and regression tests | Multi-tenant operations, quota billing, platform audit customization |
| Deployment | Local step-by-step scripts | MySQL / Redis / Asterisk / Python orchestration and Nginx deployment |
| Operations | Self-maintained | Line acceptance, load testing, monitoring, backup and annual maintenance |

Typical engagements: private deployment, carrier-line and Asterisk integration, AI agent customization, multi-tenant console delivery and annual maintenance. Quotes are per module, line count and AI scope, not per repository. For inquiries, write “callcenter commercial inquiry”, state agent scale, whether you already have Asterisk / trunks, and your AI requirements.

## FAQ

**Why is there no `sql/` directory after cloning?**
`sql/` is gitignored (`.gitignore` line 212); full dumps and scripts containing seed accounts/keys live on the internal Gitea. A public clone keeps only local working copies of incremental scripts; full initialization needs the internal SQL imported in the order given under “Quick start”.

**Can it run without Asterisk?**
The console and business skeleton (boot monolith + MySQL/Redis) start fine, but SIP registration, inbound/outbound calls, queueing, recording, CDR and softphone media depend on Asterisk 22; without a PBX the call-related APIs and pages are unavailable — that is expected.

**Is an LLM key required?**
No. With `DASHSCOPE_API_KEY` empty, startup skips AI auto-config and degrades to rule matching; the agent/model pages show configuration guidance. Providing a key and restarting loads it automatically with no code change.

**What are ports 9010 / 9000 / 3008?**
9010 is the boot monolith backend (`itxinfei-callcenter-boot-exec.jar`), 9000 the Spring Cloud Gateway in split mode, 3008 the Vite dev server. Do not run monolith and split modes at once.

**Can this be used in production as-is?**
It is **v1.0.9 alpha**: telephony resources, AI agents, the multi-tenant platform and console work, but carrier-line acceptance for outbound/inbound, agent-workbench WebRTC, statistical reports and IVR orchestration are still in progress (see [Boundaries](#boundaries)). Complete line acceptance, a security audit, load testing and backups before production.

## License and contact

This project is open sourced under the [GNU AGPL v3.0](LICENSE); upstream SmartCall / openCallHub Apache-2.0 copyright and license notices are retained in [NOTICE](NOTICE) as required by that license. Closed-source commercial use and private delivery require a commercial license.

- Email: [itxinfei@gmail.com](mailto:itxinfei@gmail.com)
- QQ: 747011882 · QQ group: [661543188](https://qm.qq.com/cgi-bin/qm/qr?k=gNgch-wCkfUu-QbI7DZSudrax2BN7vY0)
- Personal homepage: [https://itxinfei.github.io](https://itxinfei.github.io) (scan to visit)

<p align="center"><img src="wechat-qr.jpg" alt="Xinfei personal homepage QR code" width="150"/></p>

- Gitee: [gitee.com/itxinfei/itxinfei-callcenter](https://gitee.com/itxinfei/itxinfei-callcenter)
- GitHub: [github.com/itxinfei/itxinfei-callcenter](https://github.com/itxinfei/itxinfei-callcenter)

---

## Contributing

Issues and PRs are welcome — agree the direction in an Issue before writing code. The main branch is `master` (not `main`); commit messages follow Conventional Commits (`type(scope): 中文简述`). After backend changes run `mvn -DskipTests clean compile` at the root (or `mvn -pl <module> -am package` per module); after frontend changes run `npm run build` in `itxinfei-callcenter-admin-web`. The repository ships `ci.yml`, `verify.yml` and `deploy-cf-pages.yml`. Details in [`CONTRIBUTING.md`](CONTRIBUTING.md).

---

<p align="center"><sub>Xinfei Call Center · JDK 25 · Spring Boot 4.0.10 · MyBatis-Flex 1.11.8 · Asterisk 22 LTS · AGPL-3.0 · v1.0.9 alpha</sub></p>
