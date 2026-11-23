# xfhj-server · 心飞呼叫后端

这是心飞呼叫的完整服务端工程，基于 [SmartCall](https://gitee.com/gdzWork/SmartCall) 的 Asterisk AI 语音内核继续演进，并与 `xfhj-admin-web` 同仓维护。

代码已经完整并入本仓库，不需要再克隆外部后端，也没有补丁同步步骤。`mvn` 直接在当前目录编译。

## 模块

| 目录 | 职责 |
| --- | --- |
| `xfhj-boot` | 单体启动模块，产出可执行 JAR |
| `xfhj-aster` | Asterisk 内核与呼叫中心业务：AGI、AudioSocket、AMI、CDR、坐席/队列/号码/路由/外呼/多租户 |
| `xfhj-auth` | 登录、令牌、鉴权 |
| `xfhj-upms` | 用户、角色、菜单、组织、租户 |
| `xfhj-gateway` | 微服务网关 |
| `xfhj-api` | 服务间 API 契约 |
| `xfhj-common` | 公共组件 |
| `xfhj-ops` | 运维、日志、文档模块 |
| `xfhj-maxkb` | 知识库集成 |
| `sql` | 底座初始化脚本 |
| `script` | Asterisk 镜像与部署脚本 |

模块目录、Maven `artifactId`、运行时服务前缀和 JAR 名统一使用 `xfhj-`。Java 包名保留 `com.qidiangk.smart`，避免把全部源码的 import、Mapper 扫描路径和外部契约一起打散。

## 编译

```powershell
cd D:\MyCode\xfhj\xfhj-server
mvn -B -o -pl xfhj-boot -am -DskipTests package
```

产物：

```text
xfhj-server\xfhj-boot\target\xfhj-boot-exec.jar
```

## 启动

```powershell
java -jar .\xfhj-boot\target\xfhj-boot-exec.jar
```

默认监听 `9999`。数据库、Redis、Asterisk、AI Key 等配置在 `xfhj-boot/src/main/resources/application.yml`，运行时可用环境变量覆盖。

完整建库、启动、前端代理和部署步骤见仓库根目录 [`README.md`](../README.md)。

## 许可

上游 SmartCall 使用 Apache License 2.0。二次开发与分发需保留原版权声明、LICENSE 与 NOTICE。
