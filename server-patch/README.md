# server-patch · 待并入 SmartCall 的代码

这里放「心飞呼叫」新增的服务端代码，目录结构与 `smart-aster` 完全一致，**不是可独立编译的工程**，需要拷进底座后编译。

## 为什么放在补丁目录

- SmartCall 是第三方仓库（`gitee.com/gdzWork/SmartCall`），不在它的工作区里直接改，避免和上游混淆。
- 代码沿用它的技术约定：MyBatis-Flex + `JpowerBaseMapper` + `BaseServiceImpl` + `R`，拷进去即可编译。

## 并入步骤

1. 把 `smart-aster/src/main/java/...` 下的包整体拷到 SmartCall 的 `smart-aster/src/main/java/`，包名不变。
2. 在 `smartaster` 库执行 `sql/mysql_xfhj_call_center.sql`。
3. 直接编译：本批代码只用 Lambda 引用字段，没有依赖 MyBatis-Flex 生成的 `*TableDef`，不需要跑代码生成。
4. 启动 `smart-boot`，访问 `http://127.0.0.1:9999/seat/page`。

## 本批包含

| 文件 | 说明 |
| --- | --- |
| `constants/SeatStatusEnum`、`SeatTypeEnum` | 坐席状态、坐席类型 |
| `dbs/entity/seat/CallSeatDO` | 坐席实体，继承 `TenantEntity`，自带租户与审计字段 |
| `dbs/dao/seat/mapper/CallSeatMapper` | 继承 `JpowerBaseMapper` |
| `dbs/dao/seat/CallSeatDao` | 分页与工号查重 |
| `pojo/vo/seat/SeatQueryVO` | 查询条件 |
| `service/ICallSeatService`、`impl/CallSeatServiceImpl` | 增删改查、状态切换、分机绑定 |
| `controller/SeatController` | `/seat` 下 7 个接口 |

接口：`GET /seat/page`、`GET /seat/{id}`、`POST /seat`、`PUT /seat`、`DELETE /seat/{id}`、`POST /seat/{id}/status`、`POST /seat/{id}/bind-extension`。

## 未完成、需要下一步补

- **分机开通**：`bindExtension` 目前只写业务表，还没同步 Asterisk 的 `ps_aors` / `ps_auths` / `ps_endpoints`。要接 `jpower-core-asterisk` 或用 AMI 下发。
- **实时状态**：坐席状态目前靠手动接口改，真实状态（签入/通话/小休）需要从 AMI 事件或队列事件回写，并推给前端（SSE/WebSocket）。
- **权限码**：还没加 `@Function` / `@Menu` 注解，菜单与按钮权限待与 `tb_core_function` 对齐。
- **技能组、号码池、语音文件**：本批只落了 DDL，Service 与 Controller 还没写。
