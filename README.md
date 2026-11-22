# 心飞呼叫（xfhj）

AI 驱动的呼叫中心系统，覆盖呼入智能应答、IVR 编排、坐席管理、外呼任务与通话数据。

底座基于 SmartCall（Asterisk + jpower 微服务骨架），业务管理模型参考 openCallHub。

## 当前阶段

需求落地：管理端骨架已可运行，服务端新增模块以待并入底座的方式提供。

## 目录

```
xfhj
├── docs/requirements/    # 需求基线
│   ├── 01-前端脚手架说明.md
│   └── 02-管理端接口清单.md
├── sql/                  # 呼叫中心业务表 DDL
│   └── mysql_xfhj_call_center.sql
├── web/                  # 管理端前端（Vue 3 + Vite）
└── server-patch/         # 待并入 SmartCall 的服务端代码
    └── smart-aster/
```

## 本地启动

前端：

```powershell
cd D:\MyCode\xfhj\web
npm install
npm run dev        # http://localhost:3008，/api 代理到 127.0.0.1:9999
```

服务端：先把 `server-patch/` 拷入 SmartCall 的 `smart-aster`，执行 `sql/mysql_xfhj_call_center.sql`，再启动 `smart-boot`。详见 `server-patch/README.md`。

## 许可

待定（底座 SmartCall 与参考项目 openCallHub 均为 Apache 2.0，二次开发需保留原版权声明）。
