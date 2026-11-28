# RuoYi-Cloud-Plus 6.1.0 迁移方案（xfhj）

> 日期：2026-11-28
> 参考源码：`D:\MyCode\_ref\RuoYi-Cloud-Plus`（已克隆 tag `v6.1.0`）
> 现状：xfhj 995 个 Java 文件 / 584 文件引用 `top.jpower` / 1652 处 import

## 0. 一页结论

**能迁，但不是"换框架"，是"换底层 + 内化语义层"。** 逐类映射到若依的写法（路线 A）是 60–110 人日；本方案走**薄适配**（路线 B），把 jpower 的语义类内化成 xfhj 自己的模块、只把底层换成 Sa-Token / MyBatis-Plus / Dubbo3，估算 **45–70 人日**，且 625 个呼叫中心文件基本不动。

先做第 1–2 批（约 1 周）验证内化层能否编译通过，再决定是否继续——不要一次押 3 个月。

## 1. 实测基线对照（v6.1.0，非文档数字）

| 项 | RuoYi-Cloud-Plus 6.1.0 实测 | xfhj 现状 | 处理 |
|---|---|---|---|
| Spring Boot | 4.1.2 | 4.1.3 | 改 `spring-boot.version` 一行 |
| Spring Cloud | 2025.1.4 | 2025.1.5 | 改属性一行 |
| JDK | 21 | 25 | 保持 25，验证字节码 |
| 数据层 | MyBatis-Plus 3.5.18 | MyBatis-Flex 1.11.8 | 换 ORM（最大改造点） |
| 鉴权 | Sa-Token 1.46.0 | jpower 自研 JWT | 换 Sa-Token |
| RPC | **Dubbo3**（`@DubboService` / `@DubboReference`），仓库内无 openfeign 依赖 | OpenFeign | 40 个 api 文件重写 |
| 网关 | `spring-cloud-starter-gateway-server-webmvc` | `gateway-server-webflux` | 换 starter，路由配置改造 |
| 多租户 | **无**（6.0 已整体移除，仓库不存在 tenant 模块） | 43 文件用 `TenantEntity`，21 条隔离验收已过 | 自研内化 |
| 分页返回 | `R<PageResult<T>>` + `PageQuery` 入参，**无 TableDataInfo、无 BaseServiceImpl** | `Pg` + `PaginationContext` | 内化 `Pg`，适配 `PageQuery` |
| 权限数据源 | `PermissionService` 接口（`SaPermissionImpl` 实现 `StpInterface`） | `ShieldUtil` + `@Menu/@Function` 注解注册 | 自研实现 `PermissionService` |

> ⚠️ 纠正既有文档 `docs/43-底座选型对比评估-2026-11-28.md` 的一句：它写"RuoYi-Cloud-Plus 多租户：ruoyi-common-tenant 插件"——**6.1.0 实测没有这个模块**，6.0 已公告移除。决策依据要按实测走。

## 2. 五个硬差异与处理策略

### 2.1 多租户（最关键）

RuoYi 6.x 没有租户。但你的租户能力本来就在应用层：`TenantScope.current()`、`TenantScopeFilter`、业务租户守卫、PBX 物理命名空间、`tb_core_tenant` 启停配额。底座只贡献了 `TenantEntity` 基类和 `TenantBroker` 切换。

- 做法：把 `TenantEntity` / `TenantContextHolder` / `TenantBroker` / 租户拦截器搬进 `xfhj-platform-common`，用 MyBatis-Plus 的 `TenantLineInnerInterceptor` 替代原实现（列名沿用 `tenant_code`）。
- 验收：B5–B7 的 21 条隔离用例全部重跑，`root` 令牌默认只看 `000000` 这条规则不能丢。

### 2.2 语义层内化（省 1100 处改动）

1652 处 import 里，`Fc`(226)、`Pg`(118)、`R`(93)、`Wrappers`(90)、`JpowerError`(63)、`JpowerAssert`(62)、`@Menu`(21)、`@Function`(19)、`NoSqlLog`(24)、`RequestSingleBody`(9) 这些**没有 RuoYi 对应，也无需对应**——它们是 xfhj 的业务语义资产（错误码、注解驱动菜单注册、分页契约）。

做法：建 `xfhj-platform-common` 模块，包名 `com.qidiangk.xfhj.platform.*`，把它们原样搬过去（保留类名、方法签名），内部实现改到新底座。业务侧只改 import 一行。

### 2.3 ORM 换血（最大工作量）

MyBatis-Flex → MyBatis-Plus，涉及 79 个 Mapper、73 个 ServiceImpl、90 处 `Wrappers`。

- `JpowerBaseMapper` → `BaseMapperPlus`
- `JpowerServiceImpl` → 内化版（继承 MP `ServiceImpl`，保留 `selectPage` / `listByField` 旧签名）
- `Wrappers` → MP `Wrappers`（同名不同包，import 替换即可）
- 注意：Flex 的 `QueryWrapper`/`LambdaQueryWrapper` 与 MP 用法差异要逐类核对，不能只换 import。

### 2.4 RPC 换 Dubbo3

40 个 api 文件 + 各服务调用点：`@FeignClient` → `@DubboService`（服务端）/ `@DubboReference`（消费端）。注册中心复用 Nacos 3.3，不开新组件。

### 2.5 前端（xfhj-admin-web 保留）

- 不动 49 个页面的业务逻辑，只改 `apis/` 的 baseURL 与登录态（Sa-Token 头 `Authorization` / `satoken`）。
- 重写 8 个系统管理页（用户/角色/菜单/组织/字典/日志），对接 `sys_*` 接口。
- 菜单来源：保留 `@Menu` 注解注册机制 → 写入 `sys_menu`，前端动态路由契约不变。

## 3. 模块映射

| xfhj | RuoYi-Cloud-Plus | 说明 |
|---|---|---|
| xfhj-gateway | ruoyi-gateway | 换 starter + 路由配置 |
| xfhj-auth | ruoyi-auth | 登录、令牌、第三方登录策略 |
| xfhj-upms | ruoyi-modules/ruoyi-system | 用户/角色/菜单/部门/岗位/字典/参数/日志 |
| xfhj-api | ruoyi-api | 换 Dubbo 接口 |
| xfhj-common | ruoyi-common-* + xfhj-platform-common（新增） | 内化层放这里 |
| xfhj-ops | ruoyi-visual（监控） | 取舍：Spring Boot Admin 保留自建 |
| xfhj-aster | 无对应 | 完全自持（625 文件） |
| xfhj-maxkb | 无对应（ruoyi-ai 是 AI 对话，不是知识库） | 保留自建 |
| xfhj-boot | 无对应（单体启动器） | 保留，用于本地联调 |

## 4. API 对照表（按真实调用次数）

| jpower API | 次数 | RuoYi 对应 | 策略 |
|---|---|---|---|
| `Fc` | 226 | 无 | **内化保留** |
| `Pg` | 118 | `R<PageResult<T>>` | **内化保留**，出参适配 |
| `R` | 93 | `org.dromara.common.core.domain.R` | 内化同名类包装 RuoYi R |
| `Wrappers` | 90 | MP `Wrappers` | 换 import |
| `JpowerBaseMapper` | 79 | `BaseMapperPlus` | 换基类 |
| `JpowerServiceImpl` | 73 | `ServiceImpl` | 内化版 |
| `JpowerError` | 63 | `ServiceException` 错误码 | **内化保留** |
| `JpowerAssert` | 62 | 无 `Assert` | **内化保留** |
| `BaseController` | 48 | `BaseController`（只有 `toAjax`） | 内化，补 `getDataTable` |
| `TenantEntity` | 43 | 无 | **自研**（MP 租户插件） |
| `BaseService` / `BaseServiceImpl` | 41 / 41 | 无 | 内化 |
| `@Dict` | 31 | `@Translation` | 二选一，建议内化 `@Dict` 保前端契约 |
| `StringPool` | 31 | `StringConstants` | 内化常量 |
| `BaseEntity` | 30 | `BaseEntity` | 字段对齐（`delFlag`/审计字段） |
| `PaginationContext` | 26 | `PageQuery` | 内化 ThreadLocal，保留 |
| `CacheUtil` | 25 | `RedisUtils` | 换实现 |
| `NoSqlLog` | 24 | 无 | 内化 |
| `@Menu` / `@Function` | 21 / 19 | `@SaCheckPermission` | **内化注解机制**，权限写入 `sys_menu` |
| `ShieldUtil` | 17 | `LoginHelper` + `StpUtil` | 内化，底层换 Sa-Token |
| `SpringUtil` / `BeanUtil` / `MapUtil` | 15 / 13 / 9 | `SpringUtils` / hutool | 换 import |
| `JpowerConstants` | 13 | 常量类 | 内化 |
| `JpowerSpelExpressionParser` | 12 | Spring 原生 SpEL | 换 |
| `BaseDaoWrapper` | 12 | 无 | 内化 |
| `JpowerApplication` | 11 | `@SpringBootApplication` 组合 | 改启动类 |
| `JpowerException` / `BusinessException` | 11 / 9 | `ServiceException` | 内化包装 |
| `RedisService` | 10 | `RedisUtils` | 换 |
| `RequestSingleBody` | 9 | 无 | 内化参数解析 |
| `JpowerProperties` | 7 | `@ConfigurationProperties` | 内化配置类 |
| `core.asterisk.*`（20+ 类） | 190 | 无 | **原样内化进 xfhj-aster** |

**结论：约 1100 处是"换一行 import"，真正要写代码的是 20 个内化类 + 40 个 Dubbo 接口 + 平台层替换。**

## 5. 分批顺序（每批 ≤15 文件出语义摘要）

| 批 | 内容 | 工期 | 验收 |
|---|---|---|---|
| 1 | 骨架与基线：分支 `feature/ruoyi-6.1`、新建 `xfhj-platform-common`、CI（编译 + 单测 + 启动冒烟） | 2 天 | `mvn -T4 clean compile` 全绿 |
| 2 | 内化层：Fc/Pg/R/Wrappers/错误码/断言/@Menu/@Function/@Dict/PaginationContext/租户支撑 | 3–5 天 | 单测绿 + 21 条租户隔离用例绿 |
| 3 | 平台层：ruoyi-auth + ruoyi-gateway + ruoyi-system；`tb_core_*` → `sys_*` ETL；`PermissionService` 桥接 | 10–15 天 | 登录/菜单/权限/数据权限四条链路跑通 |
| 4 | RPC：40 个 api 换 Dubbo3，注册中心 Nacos 3.3 | 5–10 天 | 全服务注册 + 调用链通 |
| 5 | 业务：asterisk / maxkb 只改 import；前端 8 个系统页 + service 层 | 10–15 天 | 49 页回归 + 呼叫闭环 |
| 6 | 回归与切换：21 条租户验收 + 通话链路 + 压测基线 | 5 天 | 全绿才切主线 |

## 6. 风险清单

1. **6.1 无多租户**：租户能力全靠自研，21 条验收要全部重跑，不能拿 RuoYi 插件当保障。
2. **Dubbo3 引入运维复杂度**：多一套 RPC 协议与治理，排查链路比 Feign 重。
3. **6.x 是大版本不兼容升级**：它自己 6.0 就整体换过 Boot 4，未来大版本同样可能再来一次。
4. **asterisk 依旧只有你一个人**：迁移解决的是平台层维护，625 个呼叫中心文件与 RuoYi 无关。
5. **ORM 换血的风险集中在动态 SQL**：Flex 与 MP 的 Wrapper API 不完全等价，需逐类核对，不能批量正则替换。
6. 版本对齐只差 `4.1.2 → 4.1.3`、`2025.1.4 → 2025.1.5`，改属性即可，别为 0.0.1 卡住。

## 7. 多租户预留设计（6.1 无租户，必须自研）

结论：**RuoYi 6.1 连 `LoginUser` 都没有 `tenantId` 字段**（实测只有 userId/deptId/deptCategory/roles 等）。租户能力按"预留 + 可开关"做，不依赖底座：

| 层 | 预留做法 | 开关 |
|---|---|---|
| 数据表 | 业务表 `tenant_code` 已有；`sys_*` 平台表加 `tenant_id bigint default 0`，暂不建索引、不写业务逻辑 | 无 |
| ORM | 注册 `TenantLineInnerInterceptor`（MP 自带），忽略表白名单 `sys_config`/`sys_dict` 等公共表 | `tenant.enable=false` |
| 上下文 | `TenantContextHolder` 用 `TransmittableThreadLocal`；网关解析 → Filter 注入 → 线程池/MQ 显式透传 | 常开（值为 0 即单租户） |
| 鉴权 | 扩展 `LoginUser` 加 `tenantId`；Sa-Token `loginId` 保持 `userId`，租户放会话数据，避免改 loginId 格式 | 常开 |
| 权限 | `PermissionService` 实现里按 `tenantId` 过滤 `sys_menu`/角色，平台租户可跨租户 | 常开 |
| 缓存/锁 | Redis key 前缀 `t:{tenantId}:`；Redisson 锁名带租户；OSS 路径前缀 `tenant/{code}/` | 常开 |
| 定时任务 | SnailJob 任务按租户 fan-out，禁止全局任务里直接查业务表 | 常开 |
| PBX | 分机/队列/中继/DID 已有物理命名空间，不改 | 已有 |

三条纪律：

1. 先只加字段和上下文，拦截器默认关闭；打开 `tenant.enable=true` 之前不允许业务代码里出现 `tenantId` 判断。
2. 新表一律带 `tenant_code`，评审时当硬性项（与现有 `call_*` 保持一致）。
3. 验收复用 `docs/12-多租户隔离验收报告.md` 的 21 条用例，迁移后逐条重跑，`root` 默认只见 `000000` 这条不能变。

## 8. 第一周可执行清单

```powershell
# 1. 留退路（当前 fork 打标签）
cd D:\MyCode\xfhj
git tag -a before-ruoyi-6.1 -m "RuoYi-Cloud-Plus 迁移起点"
git switch -c feature/ruoyi-6.1

# 2. 参考源码已在本地
cd D:\MyCode\_ref\RuoYi-Cloud-Plus
git log -1 --format='%h %ad %s'

# 3. 编译验证内化层（每搬一批跑一次）
cd D:\MyCode\xfhj
mvn -T 4 clean compile -DskipTests
```

- 先做 `Fc` + `R` + `Pg` + 错误码四个类，跑一次全量编译，看真实报错面有多大。
- 报错面超过 200 处，就说明内化策略不成立，立即回到 fork 路线，别继续投入。
