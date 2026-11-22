# xfhj · 心飞呼叫

AI 驱动的呼叫中心系统，覆盖呼入智能应答、IVR 编排、坐席管理、外呼任务与通话数据。

底座基于 SmartCall（Asterisk + jpower 微服务骨架），业务管理模型参考 openCallHub。

## 当前阶段

需求落地：管理端可运行，服务端新增模块以「可并入底座」的形式提供。

技术栈基线（JDK 25 + Spring Boot 3.5.16 + MyBatis-Flex 1.11.8，Vue 3.5 + Vite 8）见 `docs/03-技术栈基线.md`。

中间件与运行时版本要求（MySQL / Redis / Asterisk / Node 的版本、端口、验收清单）见 `docs/04-中间件版本要求.md`。

## 目录

```
xfhj
├── docs/                # 需求与规范
│   ├── 00-命名规范.md
│   ├── 01-管理端前端脚手架.md
│   ├── 02-管理端接口清单.md
│   ├── 03-技术栈基线.md
│   └── 04-中间件版本要求.md
├── sql/                 # 数据库脚本
│   └── xfhj-db-call-center.sql
├── xfhj-admin-web/      # 管理端前端（Vue 3 + Vite）
└── xfhj-call-server/    # 呼叫服务端新增代码，待并入 SmartCall
    ├── README.md
    └── smart-aster/     # 与底座同名模块，保持可直接拷贝
```

命名规则见 `docs/00-命名规范.md`。

## 本地启动

前端：

```powershell
cd D:\MyCode\xfhj\xfhj-admin-web
npm install
npm run dev        # http://localhost:3008，/api 代理到 127.0.0.1:9999
```

服务端：把 `xfhj-call-server/smart-aster` 并入 SmartCall 的 `smart-aster`，执行 `sql/xfhj-db-call-center.sql`，再启动 `smart-boot`。步骤与限制见 `xfhj-call-server/README.md`。

## 许可

待定（底座 SmartCall 与参考项目 openCallHub 均为 Apache 2.0，二次开发需保留原版权声明）。
