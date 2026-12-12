# 前端技术栈定版与升级台账（itxinfei-callcenter-admin-web）

> 全局定版真源：`D:\MyCode\部署手册-中间件与数据.md` §2.2（2026-12-02 冻结，npm registry 逐项实测）
> 本文件记录：本项目当前版本 -> 基线差距 -> 升级进度。做一半失忆时先读这份。
> 注意：本项目组件库为 ant-design-vue 4.2.6（部署手册 §2.2 记档例外），基线链其余项照常执行。

## 一、定版基线（全系列 Vue 3 前端唯一口径）

| 组件 | 定版 | 组件 | 定版 |
| --- | --- | --- | --- |
| vue | **3.5.46** | vue-router | **5.6.0** |
| vite | **8.4.1** | @vitejs/plugin-vue | **6.1.1** |
| pinia | **4.1.0** | typescript | **6.0.3** |
| vue-tsc | **3.3.14** | @types/node | **26.6.11** |
| ant-design-vue | **4.2.6**（本项目例外） | less | 保留项目自有 |

## 二、本项目当前版本 -> 基线差距（2026-12-03 实测升级后）

- [x] pinia ^2.3.1 -> **^4.1.0**（peer 实测 vue ^3.5.11 满足 3.5.46）
- [x] vue-router ^4.6.5 -> **^5.6.0**（跨大版本，peer vue ^3.5.34 实测满足）
- [x] typescript ~5.9.3 -> **~6.0.3**（tsconfig 加 `ignoreDeprecations: 6.0` 过渡 baseUrl 弃用）
- [x] demo 层 TS 类型错误清零（install-demo.ts / store.ts，81ce547）
- [x] vue ^3.5.46（已对齐）
- [x] vite ^8.4.0 -> **^8.4.1**、@vitejs/plugin-vue ^6.0.11 -> **^6.1.1**（2026-12-03 patch 对齐）
- [x] stylelint ^18.1.0 -> **^18.2.0**（stylelint-less 5.0.0 peer stylelint ^18 实测兼容，lint:ui 绿）
- [x] @types/node ^26.6.11（已对齐）
- [x] eslint：实测本应用无 eslint 依赖，台账该项不适用

## 三、特殊说明

1. `src/demo/` 是演示装配层（自定义 AxiosAdapter 假数据），与业务代码解耦，
   类型修复只动 demo 层，不动业务。
2. 本项目 build 门禁 = `vue-tsc --noEmit && vite build && node scripts/check-shell-width.mjs`，三段全绿才算通过。
3. 组件库例外（ant-design-vue）已在部署手册 §2.2 记档，不参与 element-plus 基线。
