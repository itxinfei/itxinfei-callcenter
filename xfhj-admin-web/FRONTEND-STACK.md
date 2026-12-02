# 前端技术栈定版与升级台账

> 全局定版真源：`D:\MyCode\部署手册-中间件与数据.md` §2.2（2026-12-02 冻结，npm registry 逐项实测）
> 本文件记录：本项目当前版本 -> 基线差距 -> 升级进度。做一半失忆时先读这份。

## 一、定版基线（全系列 Vue 3 前端唯一口径）

| 组件 | 定版 | 组件 | 定版 |
| --- | --- | --- | --- |
| vue | **3.5.46** | vue-router | **5.6.0** |
| vite | **8.4.1** | @vitejs/plugin-vue | **6.1.1** |
| pinia | **4.1.0** | typescript | **6.0.3** |
| vue-tsc | **3.3.14** | @types/node | **26.6.11** |
| element-plus | **2.14.9**（基线） | eslint | **10.16.0** |
| typescript-eslint | **8.74.0** | stylelint | **18.2.0** |
| sass | **1.108.2** | prettier | **3.10.1** |

## 二、本项目当前版本 -> 基线差距（2026-12-02 实测）

- typescript ~5.9.3 -> 6.0.3
- pinia ^2.3.1 -> 4.1.0
- vue-router ^4.6.5 -> 5.6.0
- @vitejs/plugin-vue ^6.0.11 -> 6.1.1
- vue ^3.5.46（已对齐）
- stylelint ^18.1.0 -> 18.2.0
- ant-design-vue ^4.2.6（例外保留，不换 EP）
## 三、升级进度

- [ ] 核对 package.json 现值（实测，非估）
- [ ] 按差距升版本（精确号，不用 ^），每队改完 build 验证
- [ ] `vite build` + `vue-tsc --noEmit` 通过
- [ ] 本文档勾进度 + commit（中文 type: 简述）

## 四、升级铁律

1. 一次一队，改完 build 验证再进下一队（跨大版本中途停 = 制造新不统一）
2. 全部精确版本号，不用 `^`/`~`
3. 升完在本文档第三节勾进度，commit message 注明批次
4. 组件库：基线统一 Element Plus，既有例外（xfjz TDesign / xfhj antd）记档不换
