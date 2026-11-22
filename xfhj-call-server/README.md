# xfhj-call-server · 待并入 SmartCall 的服务端代码

这里放「心飞呼叫」新增的服务端代码，目录结构与 `smart-aster` 完全一致，**不是可独立编译的工程**，需要拷进底座后编译。

## 为什么放在补丁目录

- SmartCall 是第三方仓库（`gitee.com/gdzWork/SmartCall`），不在它的工作区里直接改，避免和上游混淆。
- 代码沿用它的技术约定：MyBatis-Flex + `JpowerBaseMapper` + `BaseServiceImpl` + `R`，拷进去即可编译。

## 并入步骤

1. 把 `smart-aster/src/main/java/...` 下的包整体拷到 SmartCall 的 `smart-aster/src/main/java/`，包名不变。
2. 在 `smartaster` 库执行 `sql/xfhj-db-call-center.sql`。
3. 直接编译：本批代码只用 Lambda 引用字段，没有依赖 MyBatis-Flex 生成的 `*TableDef`，不需要跑代码生成。
4. 启动 `smart-boot`，访问 `http://127.0.0.1:9999/seat/page`、`/skill/page`。

**注意命名冲突**：SmartCall 已有 `constants/QueueStrategyEnum`（Asterisk 队列策略，字符串枚举）。本补丁的策略枚举叫 `SkillStrategyEnum`（业务口径 0–4），通过 `asteriskStrategy()` 换算到已有的 `QueueStrategyEnum`。拷贝前先比对目标路径是否已存在同名文件，本补丁不应覆盖底座任何已有文件。

## 本批包含

| 文件 | 说明 |
| --- | --- |
| `constants/SeatStatusEnum`、`SeatTypeEnum` | 坐席状态、坐席类型 |
| `constants/SkillStrategyEnum`、`FullBusyTypeEnum`、`OverflowTypeEnum` | 技能组策略与全忙/溢出处理 |
| `constants/NumberTypeEnum`、`NumberPoolTypeEnum` | 号码类型、号码池取号策略 |
| `dbs/entity/seat/CallSeatDO` | 坐席实体，继承 `TenantEntity`，自带租户与审计字段 |
| `dbs/entity/skill/CallSkillGroupDO`、`CallSeatSkillDO` | 技能组、坐席技能关系 |
| `dbs/entity/number/CallNumberDO`、`CallNumberPoolDO`、`CallNumberPoolRelDO`、`CallNumberPoolCursorDO` | 号码、号码池、池-号码关系、取号游标 |
| `dbs/dao/seat/mapper/CallSeatMapper`、`dbs/dao/skill/mapper/*`、`dbs/dao/number/mapper/*` | 继承 `JpowerBaseMapper` |
| `dbs/dao/seat/CallSeatDao` | 坐席分页与工号查重 |
| `dbs/dao/skill/CallSkillGroupDao`、`CallSeatSkillDao` | 技能组分页、名称查重、成员关系维护 |
| `dbs/dao/number/CallNumberDao`、`CallNumberPoolDao`、`CallNumberPoolRelDao`、`CallNumberPoolCursorDao` | 号码/池分页、唯一性校验、池成员与游标维护 |
| `pojo/vo/seat/SeatQueryVO` | 坐席查询条件 |
| `pojo/vo/skill/*` | 技能组查询、坐席分配入参、成员出参 |
| `pojo/vo/number/*` | 号码/池查询、号码分配入参、池成员出参 |
| `service/ICallSeatService`、`impl/CallSeatServiceImpl` | 坐席增删改查、状态切换、分机绑定 |
| `service/ICallSkillGroupService`、`impl/CallSkillGroupServiceImpl` | 技能组增删改查、启停、成员覆盖式分配 |
| `service/ICallNumberService`、`impl/CallNumberServiceImpl` | 号码增删改查、启停，删除时清理池内关系 |
| `service/ICallNumberPoolService`、`impl/CallNumberPoolServiceImpl` | 号码池增删改查、启停、号码覆盖式分配 |
| `controller/SeatController` | `/seat` 下 7 个接口 |
| `controller/SkillGroupController` | `/skill` 下 10 个接口 |
| `controller/NumberController`、`NumberPoolController` | `/number` 6 个、`/number-pool` 10 个接口 |

接口：

- 坐席：`GET /seat/page`、`GET /seat/{id}`、`POST /seat`、`PUT /seat`、`DELETE /seat/{id}`、`POST /seat/{id}/status`、`POST /seat/{id}/bind-extension`。
- 技能组：`GET /skill/page`、`GET /skill/list`、`GET /skill/{id}`、`POST /skill`、`PUT /skill`、`DELETE /skill/{id}`、`POST /skill/{id}/enabled`、`GET /skill/{id}/seats`、`POST /skill/{id}/seats`、`DELETE /skill/{id}/seats/{seatId}`。
- 号码：`GET /number/page`、`GET /number/{id}`、`POST /number`、`PUT /number`、`DELETE /number/{id}`、`POST /number/{id}/enabled`。
- 号码池：`GET /number-pool/page`、`GET /number-pool/list`、`GET /number-pool/{id}`、`POST /number-pool`、`PUT /number-pool`、`DELETE /number-pool/{id}`、`POST /number-pool/{id}/enabled`、`GET /number-pool/{id}/numbers`、`POST /number-pool/{id}/numbers`、`DELETE /number-pool/{id}/numbers/{numberId}`、`GET /number-pool/{id}/next`。

## 编译验证

已实测：把本目录拷入 `D:\MyCode\SmartCall` 的 `smart-aster`，执行 `mvn -B -o -pl smart-aster -am -DskipTests compile`，`BUILD SUCCESS`。验证后已把拷贝出的文件删除，SmartCall 工作区只剩 `pom.xml` 的版本升级。

取号游标的 CAS 语句在真实 MySQL 8.0 上做过并发压测：8 线程 × 25 次，200 次取号无重复，5 个号码各 40 次，详见 `docs/03-技术栈基线.md`。但整条接口链路没有起应用跑过，租户列填充、MyBatis-Flex 更新拦截器在真实请求下的行为仍未验证。

## 未完成、需要下一步补

- **分机开通**：`bindExtension` 目前只写业务表，还没同步 Asterisk 的 `ps_aors` / `ps_auths` / `ps_endpoints`。要接 `jpower-core-asterisk` 或用 AMI 下发。
- **队列下发**：技能组只是字段上对应 `queues.name` / `strategy`，没有真正写 `queues.conf` 或经 AMI 建队列，也没同步 `queue_members`。
- **中继校验**：取号只挑池内启用的主叫显号，不校验该号码在对应中继上是否可用。
- **取号接口联调**：CAS 只在 SQL 层压测过，起应用后还要确认租户列自动填充、唯一键冲突重试在真实请求里按预期工作。
- **实时状态**：坐席状态目前靠手动接口改，真实状态（签入/通话/小休）需要从 AMI 事件或队列事件回写，并推给前端（SSE/WebSocket）。
- **权限码**：还没加 `@Function` / `@Menu` 注解，菜单与按钮权限待与 `tb_core_function` 对齐。
- **语音文件**：本批只落了 DDL，Service 与 Controller 还没写。
