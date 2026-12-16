# itxinfei-callcenter 项目优化评估

> 评估对象：`itxinfei-callcenter`（心飞呼叫中心，Apache-2.0，master，单 commit `cd39077`）
> 评估方式：**只读**。未修改代码、未执行会写盘的构建（`mvn` 会产生 `target/`，本次未运行）、未提交。
> 证据口径：所有结论标注 `文件:行号`；`已验证` = 直接读到；`推断` = 由代码结构推理，需运行/联调确认。
> 规模实测：Java 1546 文件 / 8.96 万行（主代码），测试 102 类 / 676 个 `@Test`；前端 Vue 67 + TS 63 文件 / 4.67 万行；内嵌 Python 46 文件 / 1.07 万行。

---

## 一页结论：最值得先做的 3 件事

**整体判断**：这是一套「能编译、能打包、单机跑得通」的高完成度单体呼叫中心，Asterisk 22 链路（AGI/AMI/ARI/AudioSocket）与 AI 实时语音是真做过的，不是壳子；但**安全边界与部署边界是靠约定维持的，代码里没有兜底**。当前最该做的不是加功能，而是把三处「约定」变成「代码强制」。

| 排序 | 事项 | 为什么先做 | 工作量 |
| :--: | --- | --- | :--: |
| **1** | **堵住 `/core/tenant/configure` 未鉴权返回租户全量配置** | 该端点同时被网关和单体两套白名单放行（`ExculdesUrl.java:23`、`AuthDefExculdesUrl.java:18`），返回体中直接带 `config`（`TenantInfoVO`），而同一份 config 在受保护接口上被注释明确标注为「含授权/密钥类信息」（`TenantController.java:126-127`）。**这是本次评估唯一需要立刻处理的漏洞**：改 1 个 VO + 1 个 Service 方法，影响面只有登录页租户解析。 | S（0.5～1 人日） |
| **2** | **把鉴权口径收敛为单一真源，并明确「按钮级授权当前是关闭的」** | 授权逻辑有 **两份平行实现**（网关 reactive `AuthFilter` 231 行 + 单体 servlet `AuthFilter` 222 行），白名单也是两份且内容已漂移；同时 `enable-function: false`（`boot/application.yml:341`）让 122 个 `@Function` 全部变成注释，占业务大头的 aster 模块 285 个端点里只有 2 个带 `@Function`。结论：**当前授权粒度实际只有「URL 前缀」一层**，任何拿到页面权限的人都能调用该前缀下的全部写接口（含 `DELETE /seat/{id}`、`POST /seat/{id}/reset-password`）。 | M（3～5 人日） |
| **3** | **固化「单实例部署」红线 + 补最小可观测性** | 13 个 `@Scheduled` 仅 `OutboundTaskScheduler` 用了 Redisson 锁；AGI 4573 / AudioSocket 18091 是固定端口独占；AudioSocket 用 Hutool 无界缓存线程池接连接（`AudioSocketServer.java:49,58`）。而主应用 `itxinfei-callcenter-boot` **没有任何 actuator 依赖**（`boot/pom.xml` 全文无 actuator），`management.*` 配置是死配置 → 无法探活、无 metrics。横扩即重复外呼、无法编排。 | M（3～5 人日） |

> 不列入前三但同样紧急：前端把 client secret 明文编译进产物（`admin-web/src/apis/auth.ts:25-26`，默认值 `SCewmm`，与 CI 真机验收脚本同值），10 个模块配置里 9 个硬编码 Nacos 口令 `123456`。见 P0-2。

---

## 一、架构与模块

### 1.1 模块清单与职责（实测 22 个 pom / 21 个子模块）

| 层 | 模块 | 职责 | Java 文件 | 测试类 |
| --- | --- | --- | --: | --: |
| 契约 | `itxinfei-callcenter-api`（+4 子模块：system/user/resource/maxkb-api） | Feign 契约、DTO、Cache 门面、`TenantDeleteGuard` | 43 | 3 |
| 契约 | `itxinfei-callcenter-common` | 常量/枚举/校验注解 | 37 | 6 |
| 平台 | `itxinfei-callcenter-platform-common` | 底座 fork：多租户插件、数据权限、Redis 包装、XSS、日志、部署启动器 | 213 | 7 |
| 平台 | `itxinfei-callcenter-platform-auth` | `@Function/@Menu`、`ShieldUtil`、JWT、`BootFeignConfig` | 26 | 3 |
| 网关 | `itxinfei-callcenter-gateway` | 鉴权、动态路由、CORS、访问日志 | 21 | 3 |
| 认证 | `itxinfei-callcenter-auth` | 5 种 GrantType、图形/短信/邮件验证码、忘记密码 | 18 | 3 |
| 业务（UPMS） | `itxinfei-callcenter-upms`（system/user/resource） | 租户、用户、角色、菜单、字典、参数、文件、短信 | 180 | 8 |
| 业务（话务） | `itxinfei-callcenter-aster` | 坐席/队列/中继/DID/路由/外呼/IVR/CDR/质检/AI 实时语音 + 内嵌 3 个 Python 服务 | **903** | 62 |
| 业务（知识库） | `itxinfei-callcenter-maxkb` | MaxKB 对接 | 40 | 2 |
| 运维 | `itxinfei-callcenter-ops`（admin/doc/log） | Spring Boot Admin、Knife4j 聚合（vendored）、操作日志 | 53 | 2 |
| 装配 | `itxinfei-callcenter-boot` | 单体启动（依赖全部业务模块） | 12 | 3 |

**依赖方向（已验证，`pom.xml` 逐模块核对）**：

```
common ──> platform-common, platform-auth
platform-auth ──> platform-common
*-api ──> common
aster ──> common, platform-auth, user-api, system-api, resource-api, maxkb-api
upms/* ──> common, *-api（不依赖任何实现模块）
gateway ──> common
boot ──> platform-auth, auth, resource, system, user, log, aster, maxkb
```

**边界判定：源码层面干净。** 全仓检索 `aster` 引用 upms 实现包（`com.itxinfei.callcenter.system.service|dbs|controller`）= 0 条，upms/auth/gateway 反向引用 `aster` = 0 条。调用一律走 `*-api` 的 Feign 接口，符合「契约层与实现层分离」。

### 1.2 边界问题（有，但不在源码层，在数据和运行时）

| # | 问题 | 证据 | 判定 |
| :--: | --- | --- | --- |
| A1 | **aster 跨模块写 upms 的表**：`PlatformTenantDao` 用裸 `JdbcTemplate` 直接 `UPDATE tb_core_tenant SET enabled/account_number/expire_time`，绕过 upms 的 `TenantService` | `aster/.../dbs/dao/platform/PlatformTenantDao.java:93-117`（UPDATE）、`:36-67`（含 4 个相关子查询的列表） | 已验证。写路径双份，upms 侧的租户缓存（`SystemCache.getTenantByCode`）不会失效，停用/改配额后登录侧可能读到旧值 |
| A2 | **`tb_core_tenant` 的租户状态检查未缓存**：`TenantScopeFilter` 每个业务请求查一次库 | `aster/.../config/TenantScopeFilter.java:62` → `PlatformTenantDao.java:84-91` | 已验证。呼叫中心是高频请求系统，这是每请求 1 次额外 DB 往返 |
| A3 | **BOOT 模式用 BeanPostProcessor 把 Feign 全部替换为本地直调**，绕过 HTTP、网关、以及网关侧的鉴权与租户头注入 | `platform-auth/.../feign/config/BootFeignConfig.java:42-49`、`:134-159`（按 `@RestController` 找本地实现，兜底「取第一个非 Feign 实现」） | 已验证。同一份业务代码在「单体/微服务」两种部署下语义不同：审计、租户拦截、限流、序列化校验全部只在其中一种下生效。兜底逻辑取「第一个非 Feign Bean」属隐式契约，改名/新增实现即静默改变调用目标 |
| A4 | **契约与控制器耦合**：`FileClient`/`SmsClient`/`SystemClient` 等 Feign 接口由 Controller 直接 `implements` | `resource/.../controller/api/SmsClientController.java:26`、`system/.../controller/api/SystemClientController.java:36` 等 9 处 | 是可用的模式，但改 Feign 签名 = 直接改 Controller 方法签名，`service-api` 变更无法独立评审；仓库自带 `scripts/verify-feign-contract.ps1` 静态对拍，**但只在手动 workflow 里跑**（`.github/workflows/verify.yml:32-34`） |
| A5 | **aster 一个模块吃掉全部话务域**：903 文件 / 8.7 万行，含 40 个 Controller、285 个端点、AI 实时语音、Asterisk 协议栈、质检、SLA、外呼、知识库 | `aster/src/main/java/.../controller/*`（40 个）、`service/impl/CallControlServiceImpl.java`（2063 行）、`realtime/RealtimeCallSession.java`（1656 行） | 已验证。业务域可按「话务资源 / 呼叫控制 / AI 实时 / 质检报表」切成 4 个模块，但要先解决跨域共享 `OutTaskDO`/`CallSeatDO` 等实体 |

### 1.3 BFF / 网关 / 鉴权口径

**没有 BFF。** 前端直接按「服务名前缀」调后端：`/api/itxinfei-callcenter-aster`、`/api/itxinfei-callcenter-auth`、`/api/itxinfei-callcenter-system`（`admin-web/src/utils/request.ts:141-150`）。聚合靠 Vite 代理 / Nginx，不靠 BFF。

**鉴权是两套实现、三份清单：**

| 位置 | 作用 | 证据 |
| --- | --- | --- |
| 网关 reactive `AuthFilter`（order 888） | 令牌存在性 → JWT 验签 → Redis 中的 URL 权限表匹配 → 注入 `auth-pass` / `data-scope` | `gateway/.../filter/AuthFilter.java:79-122` |
| 单体 servlet `AuthFilter`（`@Order(999)`） | 同一套语义的重写版，但白名单取另一份 | `boot/.../config/AuthFilter.java:80-155` |
| 白名单 A：`ExculdesUrl`（网关自有） | `/auth/**`、`/v3/api-docs-ext/**`、`/v3/api-docs/**`、`/all/restful`、`/core/system/configure`、`/core/tenant/configure` | `gateway/.../utils/ExculdesUrl.java:17-24` |
| 白名单 B：`AuthDefExculdesUrl`（platform-auth，单体用） | `/auth/**`、`/core/system/configure`、`/core/tenant/configure` | `platform-auth/.../properties/AuthDefExculdesUrl.java:16-18` |
| 白名单 C：`authProperties.skipUrl` | `/home/**`、`/record/**`、`/itxinfei-callcenter-aster/record/**` | `boot/src/main/resources/application.yml:321-325` |

**已漂移的具体点（已验证）**：

1. **api-docs 放行不一致**：网关白名单有 `/v3/api-docs/**`，单体没有 → 同一套代码，单体部署下 Swagger 需登录，网关部署下匿名可读全量接口清单；而 `knife4j.basic.enable: false`（`boot/application.yml:138-141`）。
2. **错误码口径未同步**：网关已把「令牌过期」从 407 修成 401 并注释说明（`gateway/.../AuthFilter.java:189-198`），单体仍返回 body `code=407` + HTTP 401（`boot/.../AuthFilter.java:102-103`）。
3. **信任头处理不对称**：单体在入口先剥离 `auth-pass`/`data-scope`（`boot/.../AuthFilter.java:208-213`），网关只在写 header 时 `remove` 一次（`gateway/.../AuthFilter.java:179-186`）；两者对新加的信任头都需要各自改一遍。
4. **数据权限作用域由客户端 Header 选择**：`data-scope` 的取值来自请求头 `Menu-Code`（`gateway/.../AuthFilter.java:97`、`boot/.../AuthFilter.java:139`）。租户内的可见范围因此由调用方声明哪一页来决定，而不是由「接口 → 菜单」映射决定。
5. **匿名权限匹配的"缓存"无效**：`.cache(Duration.ofMinutes(5))` 作用在**每次请求新建的 Mono 链**上（`gateway/.../AuthFilter.java:170-174`），跨请求不会复用，等于没缓存。

---

## 二、技术栈与构建

### 2.1 版本矩阵（`pom.xml` 为真源）

| 层 | 实测版本 | 位置 |
| --- | --- | --- |
| JDK | 25（`release=25`，`-parameters`，`proc=full`） | `pom.xml:26-28,374-383` |
| Spring Boot | 4.0.10（parent） | `pom.xml:7-12` |
| Spring Cloud | 2025.1.5（注意 Gateway starter 已更名 `gateway-server-webflux`） | `pom.xml:121-127`、`gateway/pom.xml:58-61` |
| Spring Cloud Alibaba / Nacos client | 2025.1.0.0 / 3.3.1 | `pom.xml:37,179-208` |
| ORM | MyBatis-Flex 1.11.8 + `spring-boot4-starter`，`mybatis-spring` 强制 4.1.0 | `pom.xml:34,238-264` |
| 连接池 | Druid（`filters: stat,wall,slf4j`，`slowSqlMillis=5000`） | `boot/application.yml:366-396` |
| 缓存 | Redis + Redisson 4.8.0 | `gateway/pom.xml:20-32` |
| 安全 | **未使用 Sa-Token / Spring Security 做业务鉴权**，自研 JWT（jjwt）+ Redis 令牌表；仅 `ops/admin` 用 Security | 全仓 `StpUtil`/`sa-token` = 0 命中 |
| 前端 | Vue 3.5.46 / Vite 8.4.1 / TS 6.0.3 / Ant Design Vue 4.2.6 / Pinia 4.1.0 / vue-router 5.6.0 / sip.js 0.21.2 | `admin-web/package.json` |
| 话务 | Asterisk 22（PJSIP/AGI/AMI/AudioSocket/ARI），`asterisk-java` | `boot/application.yml:401-443` |
| 内嵌 Python | 3 个 FastAPI 服务（asr / tts / vllmomni），10,735 行 | `aster/src/main/python/**` |

### 2.2 构建与依赖安装

- Maven 3.9+ 多模块，**无 `mvnw`**；`maven-enforcer` 强制 Maven ≥3.9、JDK ≥25（`pom.xml:406-429`，`fail=true`）→ JDK 不对直接构建失败，这一点是好的。
- 依赖门禁 `dep-guard` 默认不激活（`pom.xml:336-340,445-482`），即日常构建不校验 SNAPSHOT / 依赖收敛 / 传递降版。
- 仓库源写死阿里云 + 华为云 + Spring Milestones/Snapshots（`pom.xml:516-545`）。
- 前端 `npm ci`（`package.json` engines 锁 node ≥24.16.0 / npm ≥11；`.nvmrc` = 24.16.0）。

### 2.3 能否本地跑起来 —— **不能开箱即跑（已验证，卡 5 处）**

| # | 卡点 | 证据 |
| :--: | --- | --- |
| 1 | **建库脚本不在仓库**，README 明说「公网克隆下来的仓库没有 `sql/` 目录，这是有意为之」 | `README.md:243-255` |
| 2 | **配置默认指向内网 192.168.20.88**（MySQL/Redis/Nacos/Asterisk/AMI/ARI 全部），用户名 `xf`、口令默认空 | `boot/application.yml:371-373,394-396,39,423-426`；`.env.example:5-30` |
| 3 | **JWT 密钥无默认值且缺失即启动失败** | `platform-auth/.../utils/JwtSecrets.java:25-29`；`boot/application.yml:157-160` |
| 4 | **`.env.example` 与环境变量清单不同步**：缺 `ITXINFEI_CALLCENTER_JWT_SECRET`、`ITXINFEI_CALLCENTER_FILE_DES_KEY`、`ITXINFEI_CALLCENTER_CORS_ORIGINS`、`ASTERISK_RECORD_ALLOW_IPS` 等实际必填项 → 照抄 `cp .env.example .env` 必然启动失败 | `.env.example` 全文（48 行）对比 `boot/application.yml:157-176,296-301,401-412` |
| 5 | **网关无法独立起**：路由不在仓库，靠 Nacos 配置 `itxinfei-callcenter-gateway.yml` 下发；`boot` 又把 Nacos config/discovery 关掉（`boot/application.yml:72-76`）→ 微服务模式与单体模式都缺一环 | `gateway/application.yml:4-21`；`gateway/.../dynamic/DynamicRouteListener.java:43-51`；`ops/doc/application.yml:26-45`（内网 IP 硬编码的路由样例） |

本次评估沙箱本身也没有验证条件：`java`/`mvn` 均未安装，Node 为 22.23.4（< 24.16.0）。**构建未实跑，编译结论仅来自 pom 静态核对。**

### 2.4 外部中间件

MySQL 8.4 ×2 库（业务库 + `itxinfei_callcenter_asterisk` 实时库）、Redis、Nacos（配置+注册）、Asterisk 22（AMI 5038 / AGI 4573 / ARI 8092 / AudioSocket 18091 / SIP 5060）、可选大模型（通义/DeepSeek/电信/火山）、可选 MaxKB、可选 FastDFS/OSS/S3/七牛（`pom.xml:42-46` 多套存储实现并存）。Seata/Sentinel 显式关闭（`boot/application.yml:18-22,67-69`）。

---

## 三、质量与风险

### 3.1 测试与 CI

| 项 | 实测 | 判断 |
| --- | --- | --- |
| 单测规模 | 102 个测试类 / 676 个 `@Test`；aster 62 类覆盖业务规则（外呼节奏、路由分派、配额、看门狗、DNC、质检…） | 对「纯逻辑」覆盖尚可 |
| 覆盖率工具 | **无 JaCoCo、无 surefire 配置**（`grep jacoco/surefire --include=pom.xml` = 0） | 没有覆盖率数字，也没有门禁 → 覆盖退化不可见 |
| 集成测试 | 无 DB / 无 Testcontainers / 无 `@SpringBootTest` 全链路；`BootFeignConfig`、多租户插件、租户拦截器这些**最容易出事的层没有测试** | 高 |
| 前端 E2E | 3 个 spec / 15 个用例，跑 `dev:demo` + mock，不依赖后端（`playwright.config.ts:24-31`） | 只能证明「页面能打开」，证明不了接口对得上 |
| CI 后端 | `mvn -q -DskipTests install` + `mvn test`（`.github/workflows/ci.yml:23-26`） | 合理 |
| CI 前端 | `npm ci` → `type-check` → `test:e2e`（`ci.yml:43-46`） | **漏了 `lint:ui`（stylelint + 内联样式）与 `npm run build`**，而 `AGENTS.md` 要求提交前三件套。样式门禁存在但不在流水线里 |
| 契约校验 | `verify-feign-contract.ps1` / `verify-api-contract*.ps1` / `verify-multitenant.ps1` 等 13 个脚本只在 `verify.yml`（self-hosted、`workflow_dispatch`）里跑 | 契约与多租户隔离**不随 PR 校验** |
| 构建门禁 | `dep-guard`（`requireReleaseDeps`/`dependencyConvergence`）默认不启用 | 依赖乱版无自动拦截 |

### 3.2 安全

| 风险 | 证据 | 级别 |
| --- | --- | --- |
| 未鉴权端点返回租户全量配置 | `ExculdesUrl.java:23` + `AuthDefExculdesUrl.java:18` + `TenantController.java:148-151` + `TenantServiceImpl.java:286-301`（`.setConfig(tenantDao.config(...))`）+ `TenantController.java:126-127`（自述含密钥） | **P0** |
| 前端内置 client secret | `admin-web/src/apis/auth.ts:25-26` 默认 `admin:SCewmm`，Vite 默认值直接编译进产物；与 `verify.yml:11` 脚本凭据同值 → 客户端校验（`ClientInterceptor.java:64-66`）对攻击者无门槛 | **P0** |
| Nacos 口令硬编码 | 9/10 个模块 `password: 123456`（`gateway:15`、`auth:15`、`upms/*:15`、`maxkb:19`、`ops/*:15-16`），仅 aster 用 `${NACOS_PASSWORD:}`（`aster/application.yml:19`） | P1 |
| 按钮级授权实际关闭 | `enable-function: false`（`boot/application.yml:341`）；aster 285 端点仅 2 个 `@Function`；upms 176 端点 122 个 `@Function` 全部失效 | P1 |
| 对象级授权缺失（IDOR） | `SeatController.java:131-146`：任意登录用户可读任意坐席 SIP 明文口令（`POST /seat/{id}/client-profile`）并重置（`/reset-password`），无 `@Function`、无归属校验 | P1 |
| 数据权限作用域可被调用方选择 | 同 1.3-4 | P1 |
| Webhook SSRF | 目标 URL 完全由租户填写并服务端直发（`WebhookDispatcher.java:241-252`），无内网/回环地址拦截 | P1 |
| 令牌存 localStorage | `admin-web/src/utils/auth.ts:7-11`，XSS 即可导出；无 httpOnly Cookie 方案 | P2 |
| 访问日志记录全量 header+body | `AccessLogGlobalFilter` 打印 `Authorization` 与请求体（默认关闭，需 `gateway.log=true`） | P2 |
| 请求日志含 PII | 开启后打印 `query`（`RequestLoggingFilter.java:40`），而短信验证码接口手机号在 path（`AuthController.java:184`） | P2 |
| 邮件正文拼接未校验 `domain` | `AuthController.java:227`：`domain` 来自请求体直接拼进 `<a href>`，可构造钓鱼链接/HTML 注入 | P2 |
| 录音回传口无令牌，只靠 IP 白名单 | `RecordController.java:43-79`；白名单默认含 `127.0.0.1` 与内网 IP（`boot/application.yml:407`）。若前面挂网关，`getRemoteAddr()` 恒为网关 IP → 白名单形同虚设 | P1（取决于部署形态，需确认） |

### 3.3 性能

| 问题 | 证据 | 影响 |
| --- | --- | --- |
| Redis `KEYS` 命令，且列表页 N+1 | `RedisService.java:404-405`（`redisTemplate.keys`）；`CoreUserServiceImpl.java:88` 在 `forEach` 里**每行用户调一次** | 用户列表 10 行 = 10 次全键空间扫描；线上 Redis 会整体卡顿 |
| 每业务请求查一次租户状态 | `TenantScopeFilter.java:62` | 高频接口固定 +1 次 DB 往返 |
| 匿名权限匹配缓存失效 | 同 1.3-5 | 每个匿名请求打一次 role 服务 |
| Webhook 固定 2 线程 + 100 容量，满则丢最旧 | `WebhookDispatcher.java:74-100` | 200 路并发场景下事件被丢弃（有失败回写，但事件本身没了） |
| AGI 线程池未配置 | `AsteriskAgiProperties.java:17,21` 有 `poolSize`/`maxPoolSize`，`boot/application.yml:437-438` 只配了 `port` | 并发上限取决于 asterisk-java 默认值；README 记录 300 路只通 255（`README.md:334`），与此一致 |
| AudioSocket 用无界缓存线程池接连接 | `AudioSocketServer.java:49,58`（`ThreadUtil.execute`），backlog 128 | 连接风暴下线程数无上限 |
| 每通实时会话独占 1 个平台线程执行器 | `RealtimeCallSession.java:282-285`、`DbRealtimeUsageStore.java:31-33`、`RealtimeTurnRecorder.java:69-71` | 200 路 ≈ 200+ 平台线程；Java 25 已可用虚拟线程，此处未用 |
| 年轻项目已重写 Spring Data Redis 连接层 2857 行 | `CallcenterRedisConnection.java:53`（`implements RedisConnection`），自注释已承认「待上游移除后需重写」 | 每次升级 Spring Data Redis 都可能编译不过 |

### 3.4 数据一致性

- **多实例不安全（已验证）**：13 个 `@Scheduled` 中仅 `OutboundTaskScheduler` 用 Redisson 锁；`CdrRecoveryScheduler`、`ChannelWatchdogScheduler`、`RecordRetentionScanner`、`VoicemailTicketService`、`QualityAutoSampleScheduler`、`QueueStatusPoller`、`SeatStatusSyncListener` 均无分布式锁（逐个 grep `RLock|tryLock|redisson` = 0）。
- **非请求线程不做租户过滤**：`CallcenterTenantHandler.java:40-48` 对定时任务/MQ 返回 `null`（不过滤）→ 后台任务必须自己保证租户正确，`WebhookDispatcher` 已做到（`submit()` 显式 `TenantBroker.applyAs`），其余未见同等保护。
- **租户写路径双份**：见 A1。
- **外呼并发位与回写**：有 Redis 自增占位 + `stale-minutes` 回收（`OutboundTaskScheduler.java:102-137`），设计合理；但依赖 AMI 事件回写，AMI 断连期间靠超时兜底。
- **事务**：113 处 `@Transactional`，未见跨网络调用包在事务内的明显反模式。

### 3.5 可观测性

| 项 | 实测 | 判断 |
| --- | --- | --- |
| 健康检查 | **boot 无 actuator 依赖**，`management.endpoints.web.exposure.include: health,info`（`boot/application.yml:119-127`）是死配置 | 主应用无法探活，K8s/负载均衡无从判断；只有 gateway 有 actuator |
| Metrics | 无 micrometer / Prometheus，无 `/actuator/metrics`、无 JVM/连接池/队列指标 | 容量只能靠外部压测 |
| Tracing | `TraceIdLayout` 优先取 SkyWalking TID，缺失回落 MDC（`log/trace/TraceIdPatternConverter.java:29-31`），但**没有设置 MDC 的入口**（除异常处理器 `CallcenterExceptionHandler.java:246`） | 不接 SW agent 时日志里没有 traceId，一个通话跨 AGI/AMI/异步线程无法串起来 |
| 日志 | logback file/elk/skywalking 三套 + 按天滚动（`resources/itxinfei-callcenter-log/*.xml`） | 完备 |
| 演练/压测 | 有 SIPp 脚本与压测基线（`scripts/stress-inbound-sim.ps1`、README 记录 200/300/800 路） | 优于同类项目 |

---

## 四、优化清单

> 工作量口径：S ≈ 0.5～2 人日，M ≈ 3～5 人日，L ≈ 8～15 人日。影响面写「改哪里、谁会受影响」。

### P0（必须先做，安全/正确性）

| ID | 问题 | 证据 | 建议方案 | 影响面 | 工作量 |
| --- | --- | --- | --- | --- | --- |
| P0-1 | 未鉴权端点返回租户全量 `config`（自述含授权/密钥） | `ExculdesUrl.java:23`；`AuthDefExculdesUrl.java:18`；`TenantController.java:148-151`；`TenantServiceImpl.java:286-301`；`TenantInfoVO` 字段 `config` | ① 新增 `TenantPublicInfoVO`（只留 `tenantCode/domain/title`），`queryByDomain` 改返回它；② 若登录页确需个别项，用白名单字段显式列出；③ 两个白名单类收敛为一份（见 P1-1） | 只影响登录页租户解析；管理端租户详情仍走受保护的 `/config/{id}`（root 校验在 `TenantController.java:127`） | S |
| P0-2 | 前端内置 client secret；Nacos 口令硬编码 | `apis/auth.ts:25-26`；9 处 `password: 123456` | ① 前端删除默认 secret，改由部署注入并接受「client secret 不是安全边界」的事实，真正的门槛放到登录失败计数（已有）+ IP 频控；② 10 个 `application.yml` 统一 `${NACOS_PASSWORD:}`，并在启动时校验非空；③ 轮换现网 Nacos 口令 | 前端构建参数、所有模块启动配置、CI verify 脚本凭据口径（`verify.yml:11`） | S~M |

### P1（1～2 个迭代内）

| ID | 问题 | 证据 | 建议方案 | 影响面 | 工作量 |
| --- | --- | --- | --- | --- | --- |
| P1-1 | 鉴权两份实现 + 三份白名单已漂移 | 1.3 表；`gateway/.../AuthFilter.java` vs `boot/.../AuthFilter.java`；`ExculdesUrl` vs `AuthDefExculdesUrl` vs `skipUrl` | 抽出 `platform-auth` 里的 `AuthorizationPolicy`（路径→是否放行、是否有权限、是否 root），两处只做「取 token / 写响应」适配；白名单合并为一份常量 + 配置；补一组针对同一份用例表驱动测试，跑在两套实现上 | gateway、boot、auth、所有单测 | L |
| P1-2 | 按钮级授权实际关闭，aster 285 端点仅 2 个 `@Function` | `boot/application.yml:341`；`@Function` 计数：aster 2 / upms 122 | 二选一并写进文档：① 明确「只做 URL 级授权」并删除误导性 `@Function`；② 前端补 `Menu-Code` 注入后把 `enable-function` 置 true，并给 aster 写接口批量补 `@Function` | 前端 request 拦截器、122+285 个端点、角色授权数据 | L |
| P1-3 | 坐席 SIP 明文口令可被任意登录用户读取/重置（IDOR） | `SeatController.java:131-146` | 加 `@Function` + 归属校验（`seat.userId == currentUser` 或 root/租户管理员），并对 `client-profile` 记操作审计 | 坐席管理页、坐席工作台、对外 API 文档 | S |
| P1-4 | 数据权限作用域由客户端 `Menu-Code` 决定 | `gateway/.../AuthFilter.java:97`；`boot/.../AuthFilter.java:139` | 建「接口路径 → menuCode」服务端映射表（可从 `@Function(menus=...)` 注解自动生成），忽略客户端传入值 | 数据权限全链路、upms 授权数据 | M |
| P1-5 | 单体/微服务两种部署语义不一致（Feign 本地直调） | `BootFeignConfig.java:42-49,134-159` | 明确 BOOT 为唯一支持形态，把 `BootFeignConfig` 的「兜底取第一个 Bean」改成「找不到即启动失败」；微服务模式若保留则补契约测试 | platform-auth、所有 Feign 调用方 | M |
| P1-6 | 主应用无 actuator，无 metrics/trace | `boot/pom.xml` 无 actuator；`boot/application.yml:119-127` | 加 `spring-boot-starter-actuator` + `micrometer-registry-prometheus`，暴露 `health,prometheus`；给 AGI/AMI/AudioSocket/外呼队列补自定义 Gauge；接入可选的 SW agent 并在 filter 里生成/透传 traceId | boot、gateway、运维看板 | M |
| P1-7 | 单实例红线未固化：13 个定时任务仅 1 个加锁 | 3.4 节 | ① 文档写明「单实例部署」并禁止横扩；② 或给 6 个无锁任务统一套 `TenantBroker` + Redisson 锁模板（`OutboundTaskScheduler` 已有可复用范式） | aster 全部定时任务、部署方案 | M |
| P1-8 | AGI/AudioSocket 并发无上限、线程模型未用虚拟线程 | `AsteriskAgiProperties.java:17,21`；`boot/application.yml:437-438`；`AudioSocketServer.java:49,58`；`RealtimeCallSession.java:282` | 显式配置 `agi.pool-size/max-pool-size`；AudioSocket 换 `newVirtualThreadPerTaskExecutor()` + 连接数上限与拒绝策略；补一个并发压测门槛用例 | 并发容量、压测基线需重测 | M |
| P1-9 | Redis `KEYS` + 列表页 N+1 | `RedisService.java:404-405`；`CoreUserServiceImpl.java:88`；`AuthController.java:123,131`；`UserController.java:148` | 在线状态改用 `SCAN` 或独立 `Set` 维护；用户列表改为一次 `SCAN/pipeline` 批量取 | 用户列表、登录单端互踢、退出登录 | S~M |
| P1-10 | 每请求查租户状态、匿名权限缓存无效 | `TenantScopeFilter.java:62`；`gateway/.../AuthFilter.java:170-174` | 租户启用状态进本地 Caffeine（TTL 30～60s）+ 停用时主动清 Redis 令牌；匿名权限改为 `Caffeine<key, List<String>>` 缓存 | 所有业务请求、租户停用链路 | S |
| P1-11 | 跨模块写 `tb_core_tenant`，upms 缓存不失效 | `PlatformTenantDao.java:93-117` | 把租户状态/配额写回收到 upms `TenantService`（或抽出 `tenant-api`），aster 只读 | aster 平台租户页、upms 租户服务、缓存 | M |
| P1-12 | Webhook：2 线程/100 队列丢事件 + SSRF | `WebhookDispatcher.java:74-100,241-252` | 队列改有界 + 持久化重试表（已有 `webhook_log` 可复用）；URL 增加内网/回环/元数据地址黑名单；`retry()` 移出请求线程 | webhook 全链路 | M |
| P1-13 | CI 未覆盖样式门禁与 build；契约/多租户校验只在手动 workflow | `ci.yml:43-46`；`package.json:19`；`verify.yml:32-74` | ci.yml 增加 `npm run lint:ui` 与 `npm run build`；把纯源码可跑的 `verify-feign-contract.ps1` 挪到 ci.yml（无需 DB） | CI 时长 +2～3 分钟 | S |
| P1-14 | 重复 `application.yml`：同 key 相反取值，谁生效取决于 classpath 顺序 | `boot/src/main/resources/application.yml:54`（`request-timeout: 3600000`）vs `aster/src/main/resources/application.yml:8`（`-1`）；两者 `server.port` 都是 9010；共 8 份同名文件 | 各业务模块的 `application.yml` 改名为 `application-<module>.yml` 或放 `META-INF`，只保留 boot 一份根 `application.yml`；补启动自检打印「最终生效端口/超时」 | 所有模块启动、SSE 推流 | S~M |
| P1-15 | 录音回传口只靠 IP 白名单，前置网关后失效 | `RecordController.java:43-79`；`boot/application.yml:407` | 改为「一次性令牌 + IP」双因子：Asterisk 拨号串里带 `?token=<hmac(recordId)>`，服务端校验；或固定 aster 直连不经过网关并写进文档 | Asterisk dialplan、录音链路 | M |

### P2（清理与技术债）

| ID | 问题 | 证据 | 建议 | 工作量 |
| --- | --- | --- | --- | --- |
| P2-1 | 61 个接口裸返回 DO，违反仓库自身约定（`CONTRIBUTING.md:36`「出参用 VO，不裸返回实体」） | `grep "public R<.*DO>" aster/controller` = 61 | 按访问频次分批改 VO，先改含敏感/内部字段的实体 | L |
| P2-2 | Undertow 配置与日志级别为死配置（Boot 4 已移除 Undertow） | `boot/application.yml:4-16,360`；`pom.xml:101` 注释已说明迁回 Tomcat | 删除 `server.undertow.*` 与 `logging.level.io.undertow`，改配 `server.tomcat.threads.*` | S |
| P2-3 | `spring.mail` 硬编码个人邮箱与占位口令 | `boot/application.yml:287-293` | 全改环境变量；确认 `MailHelper` 是否仍需要该配置 | S |
| P2-4 | 文档口径漂移：README 说 17 个模块 / 9999 端口 / 110 路由 / 13 页面 | `README.md:46`（17 模块）、`:267`（9999）vs 实测 22 个 pom、`boot/application.yml:3`（9010）、51 条前端路由 | 以 `pom.xml` 与配置文件为准刷新 README；把「模块数/端口」做成脚本校验 | S |
| P2-5 | 代码注释引用仓库内不存在的内部文档 | `ci.yml:14-15`（docs/08）、`boot/application.yml:340`（docs/64）、代码里 2 处 `docs/64`、1 处 `docs/42`；`.gitignore:132-133` 把 docs 账号文档排除 | 注释改为「见内部文档 <主题>」不写编号，或在仓库放 `docs/index.md` 列出编号→标题映射 | S |
| P2-6 | 20MB 构建产物入仓（Astro 站点 + `_astro` 哈希资源 + 5.6MB demo） | `docs/`（386 文件）、`deploy-cf-pages.yml:58`（直接 `pages deploy docs`，无构建步骤） | 站点源码单独仓或在 CI 里构建；`docs/` 只留 `images/` 与品牌物料 | M |
| P2-7 | vendored 上游源码混在自己的包结构里 | `ops/itxinfei-callcenter-doc/.../com/github/xiaoymin/knife4j/**`（6 个类）；`platform-common/.../redis/connection/CallcenterRedisConnection.java`（2857 行重写 Spring Data Redis 内部实现） | doc 模块改为依赖官方 knife4j 聚合 starter；Redis 前缀能力改用 `KeySerializer` 或 `RedisTemplate` 包装，别实现 `RedisConnection` | L |
| P2-8 | 内嵌 Python 三服务（1.07 万行）不在 Maven 构建与 CI 里 | `aster/src/main/python/{asr,tts,vllmomni}` 各带 Dockerfile/requirements | 独立仓或独立 CI job（lint + 构建镜像），并在 README 标注它们不属于 Java 交付物 | M |
| P2-9 | 业务异常返回 HTTP 200（仅 body `code`），与鉴权失败返回 401/403 口径不一致 | `CallcenterExceptionHandler.java:238-256`；对照 `boot/.../AuthFilter.java:103,111` | 统一「HTTP 状态 = 语义状态」，或在网关/前端明确只认 body code 并写进文档 | S |
| P2-10 | `printStackTrace` 6 处、异常被吞 | `platform/util/BufferUtil.java:37`、`FileType.java:73`、`OkHttp.java:445`、`dbs/page/PageFilter.java:68,90` | 换 logger 并带上上下文；`PageFilter` 的异常吞掉会导致分页静默失效 | S |
| P2-11 | 依赖门禁默认不启用 | `pom.xml:336-340,445-482` | CI 后端 job 加 `-Pdep-guard`；先把已知 `dom4j` 例外处理掉 | S |
| P2-12 | 容量结论只有单机；无多实例方案 | `README.md:333-335`；端口独占与无锁定时任务 | 若产品要横扩，需要在 P1-7 基础上重做会话路由（Asterisk 侧按节点注册） | L |

---

## 五、无法验证 / 需业务方确认

1. **`tb_core_tenant.config` 到底存了什么**：SQL 不在仓库，只能依据 `TenantController.java:126-127` 的注释判断「含授权/密钥类信息」。这决定 P0-1 的定级是否需再提一档。
2. **部署形态**：单 JAR（boot 9010）直连，还是 gateway(9000) + 多服务？决定 P1-5、P1-15 和录音白名单的实际风险。
3. **构建是否可复现**：本沙箱无 JDK/Maven，未执行 `mvn -DskipTests install`；pom 里大量手写 `dependencyManagement` 锁定（Jackson 2.21.8、nacos 3.3.1、mybatis-spring 4.1.0）说明历史上踩过坑，但**未实测当前能否构建成功**。
4. **`mvn test` 是否全绿**：676 个用例未执行；CI 注释提到 `ops/admin`、`ops/doc` 不写单测（`ci.yml:14-15`）。
5. **前端 `npm ci` 可行性**：`package-lock.json` 存在，但未执行；Node 版本门槛 24.16.0 较新。
