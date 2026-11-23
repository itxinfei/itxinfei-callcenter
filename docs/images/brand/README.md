# 心飞呼叫 · 品牌资产

这套资产放在 `docs/images/brand/`，用于 README、管理端登录页、空状态、404、App 图标与模块入口。旧版 `docs/images/logo.png` 没有覆盖，留在原位置作历史稿。

## 品牌基准

| 项 | 值 |
| --- | --- |
| 品牌名 | 心飞呼叫 / XINFEI CALL CENTER |
| 品牌蓝 | `#2F6BFF` |
| 品牌青 | `#19C6FF` |
| 墨色 | `#0B1F3A` |
| 夜间底色 | `#071528` |
| 辅助紫 | `#7C5CFF`，只做小面积点缀 |

图形母题是“心形 + 声波 + 机翼”：左侧心形由对话气泡轮廓收束而成，右侧展开为声波羽翼，底部一条飞行弧线。小尺寸先看心形与机翼剪影，再看内部两条声波。

## Logo

| 文件 | 尺寸 | 用途 |
| --- | --- | --- |
| `logo-horizontal.png` | 2400×800，透明 | 浅色背景主标 |
| `logo-horizontal-white.png` | 2400×800，透明 | 深色背景反白主标 |
| `logo-horizontal-dark.png` | 2400×800，透明 | 单色印刷、浅底压深 |
| `logo-stacked.png` | 1200×1480，透明 | 竖版主标、海报、登录页 |
| `logo-stacked-white.png` | 1200×1480，透明 | 深色竖版 |
| `logo-mark.png` | 1024×1024，透明 | 图形标、水印、扩展物料 |
| `logo-mark-white.png` | 1024×1024，透明 | 深色底图形标 |
| `logo-mark-dark.png` | 1024×1024，透明 | 单色图形标 |

## App 与头像

| 文件 | 尺寸 | 用途 |
| --- | --- | --- |
| `app-icon-1024.png` | 1024×1024 | App Store / 桌面图标母版 |
| `app-icon-dark.png` | 1024×1024 | 深色版 App 图标 |
| `favicon-512.png` | 512×512 | PWA / 高清 favicon |
| `favicon-192.png` | 192×192 | Android / PWA |
| `favicon-32.png` | 32×32 | 浏览器标签页 |
| `favicon.ico` | 16/32/48 多尺寸 | 传统 favicon |
| `avatar-default.png` | 1024×1024，圆形透明 | 默认用户头像、客服头像 |

App 图标是满幅方形，圆角交给系统裁切；`readme-banner.jpg` 和 `og-cover.jpg` 里展示时才套圆角。

## 软件图片

| 文件 | 尺寸 | 用途 |
| --- | --- | --- |
| `readme-banner.jpg` | 1600×560 | README 头图 |
| `og-cover.jpg` | 1200×630 | 仓库分享、Open Graph 封面 |
| `login-visual.png` | 1200×1200，透明 | 登录页右侧主视觉 |
| `empty-state.png` | 1200×900，透明 | 列表空状态、无排队、无数据 |
| `not-found.png` | 1200×900，透明 | 404 / 连接失败页 |
| `icon-set-sheet.png` | 1800×1400 | 16 枚模块图标总览 |

## 模块图标

16 枚，统一 512×512 画布、1.5/24 线宽、圆角端点：

`工作台`、`租户后台`、`坐席管理`、`技能组`、`线路管理`、`号码管理`、`DID 归属`、`语音文件`、`日程管理`、`路由管理`、`通话记录`、`外呼任务`、`智能体`、`排队队列`、`权限安全`、`系统设置`。

| 目录 | 内容 |
| --- | --- |
| `icons/line/` | 透明底线性版，适合白底页面、侧边栏、表格操作区 |
| `icons/tile/` | 蓝色圆角底板版，适合模块入口、工作台卡片、配置中心 |
| `icons/line/svg/` | 线性版 SVG 源文件 |
| `icons/tile/svg/` | 底板版 SVG 源文件 |
| `icons/line/*.png`、`icons/tile/*.png` | 512×512 PNG，可直接缩放 |

文件名统一为 `icon-<模块>.png` / `icon-<模块>.svg`，模块名用英文短名，例如 `icon-outbound.png`、`icon-agent.png`。

## 使用建议

- 浅色页面用 `logo-horizontal.png`；深色登录页、Banner 用 `logo-horizontal-white.png`。
- 24–32 px 场景优先用线性图标；低于 24 px 时改用底板图标，避免细线糊掉。
- 登录页插画、空状态、404 都带透明通道，可直接叠在深色或浅色容器上；空状态已去掉白色填充，只剩线稿。
- 图标和 Logo 都没有做商标检索，正式对外注册前需要另行查重。
