# xfhj-admin-web · 心飞呼叫管理端

基于 openCallHub 前端工程骨架重建，业务页面按心飞呼叫的需求重写。

## 技术栈

Vue 3.4 + TypeScript + Vite 5 + Pinia + ant-design-vue 4 + Less

## 启动

```bash
npm install
npm run dev
```

默认 `http://localhost:3008`，`/api` 由 vite 代理到 `http://127.0.0.1:9999`（smart-boot 单体模式）。
如走微服务网关，启动前设置：

```bash
# PowerShell
$env:VITE_PROXY_TARGET = "http://127.0.0.1:9000"
```

或在 `xfhj-admin-web/.env.local` 写入：

```
VITE_PROXY_TARGET=http://127.0.0.1:9000
```

## 目录

```
src
├── apis/        # 接口封装，按后端模块划分
├── consts/      # 静态常量（菜单等）
├── layouts/     # 页面框架
├── router/      # 路由与登录守卫
├── styles/      # 设计变量与全局样式
├── utils/       # 请求、登录态
└── views/       # 页面，按业务域分目录
```

## 约定

- 接口统一走 `src/utils/request.ts`，成功码兼容 `0` / `200`。
- 颜色、圆角、间距只改 `src/styles/main.less` 里的 `--xf-*` 变量。
- 规划中但未接后端的模块统一挂 `/views/placeholder`，接入后替换。
- 目录与文件命名见 `../docs/00-命名规范.md`。
