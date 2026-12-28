# itxinfei-callcenter-admin-web · 心飞呼叫管理端

Vue 3 管理端，负责坐席、技能组、号码池、线路、路由、通话记录、外呼任务和 AI 智能体配置。工程骨架参考 openCallHub，页面与交互按心飞呼叫的业务重写。

## 技术栈

| 组件 | 版本 |
| --- | --- |
| Vue | 3.5.46 |
| Vite | 8.4.1 |
| TypeScript | 6.0.3 |
| Element Plus | 2.14.9 |
| Pinia / vue-router | 4.1.0 / 5.6.0 |
| axios / dayjs / Less | 1.21.1 / 1.11.23 / 4.9.1 |
| Playwright（e2e） | 1.65.2 |
| Node.js | >= 24.16.0（npm >= 11） |

## 启动

前置：Node.js >= 24.16、npm >= 11。接口默认打本机单体后端 `itxinfei-callcenter-boot`（**9010**，端口出处与联调口径见仓库根 README）；不启动后端也能用演示模式。

### 演示模式（免后端）

```powershell
npm ci
npm run dev:demo
# http://localhost:3008/itxinfei-callcenter/demo/admin/
```

走 `demo/` 装配层的 mock 数据，账号 `admin` / `123456`、租户编码 `DEMO`；子路径来自 `.env.demo` 的 `VITE_BASE`（演示站与正式站同 URL 分开部署）。e2e 的 webServer 也是起这个模式，端口 3009。

### 连真实后端

源码不内置客户端凭据（DEC-01）：`VITE_ITXINFEI_CALLCENTER_CLIENT_CODE` / `VITE_ITXINFEI_CALLCENTER_CLIENT_SECRET` 为空时登录会直接报「登录凭据未配置…」，必须先注入再启动。

```powershell
# 方式一：建 .env.local（已被 .gitignore 忽略，本地专用；UTF-8 无 BOM）
# 内容：
#   VITE_ITXINFEI_CALLCENTER_CLIENT_CODE=admin
#   VITE_ITXINFEI_CALLCENTER_CLIENT_SECRET=SCewmm

# 方式二：启动前内联注入
$env:VITE_ITXINFEI_CALLCENTER_CLIENT_CODE="admin"
$env:VITE_ITXINFEI_CALLCENTER_CLIENT_SECRET="SCewmm"
npm run dev
```

模板见 `.env.example`；`admin:SCewmm` 是 `tb_core_client` 里的公开客户端标识（非机密），取值口径见 `docs/19 §2.1`。

`/api` 默认代理到 `http://127.0.0.1:9010`（单体 boot）；走微服务网关时改指网关端口：

```powershell
$env:VITE_PROXY_TARGET = "http://127.0.0.1:9000"
npm run dev
```

后端本地启动：仓库根 `scripts/run-boot-vm.ps1`（读 `.env.vm`，需先 `mvn -pl itxinfei-callcenter-boot -am -DskipTests package` 出 jar）。

## 接口前缀与认证

SmartCall 单体启动后，控制器实际前缀不是根路径：

| 用途 | 前端 baseURL | 后端实际前缀 |
| --- | --- | --- |
| 业务接口 | `/api/itxinfei-callcenter-aster` | `/itxinfei-callcenter-aster/*` |
| 登录/刷新/登出 | `/api/itxinfei-callcenter-auth` | `/itxinfei-callcenter-auth/*` |

认证头有两个，不能混：

- 登录客户端识别码：`itxinfei-callcenter-auth: Basic base64(clientCode:clientSecret)`；源码**没有内置默认值**（DEC-01），缺失即报「登录凭据未配置」。本地与 CI 均靠构建期注入 `VITE_ITXINFEI_CALLCENTER_CLIENT_CODE/SECRET`，管理端取 `admin:SCewmm`（来自 `tb_core_client`）；生产换成真实值；
- 业务 Token：`Authorization: itxinfei-callcenter <accessToken>`，`itxinfei-callcenter` 是响应里的 `tokenType`；
- 原 `Authorization: Bearer <token>` 写法在 itxinfei-callcenter 鉴权下不生效，会全部 401。

## 构建

```powershell
npm run build      # vue-tsc --noEmit && vite build && check-shell-width
npm run type-check # 只做类型检查
npm run lint:ui    # stylelint + 模板内联样式扫描
npm run format     # Prettier 格式化 src/
npm run test:e2e   # Playwright：起 dev:demo(3009) 跑 smoke/interaction/paths
```

首次跑 e2e 需装浏览器内核：`npx playwright install chromium`（仅缺 headless shell 时可用 `npx playwright install chromium --only-shell`）。用例类名为 Element Plus 口径（`.el-table__row`/`.el-dialog` 等），改动页面组件时按此校准。

构建产物在 `dist/`（演示构建落 `dist-demo/`）。生产环境用 Nginx 托管静态文件并反向代理 `/api`，不要把 Vite 预览服务直接对外。

## 页面

下表与 `src/router/index.ts` 逐条一致（2026-12-17 核对），页面均已接后端；仅 `views/placeholder` 为保留空壳。

| 路由 | 页面 |
| --- | --- |
| `/dashboard` | 工作台（今日话务/坐席/告警聚合） |
| `/platform/tenant` | 租户后台 |
| `/calling/seat` | 坐席管理 |
| `/calling/workbench` | 坐席工作台（含顶栏状态切换） |
| `/calling/skill` | 技能组 |
| `/calling/trunk` | 线路管理 |
| `/calling/line-provider` | 线路供应商 |
| `/calling/number` | 号码管理 |
| `/calling/did` | DID 归属 |
| `/calling/voice` | 语音文件 |
| `/calling/schedule` | 日程管理 |
| `/calling/seat-schedule` | 坐席排班 |
| `/calling/route` | 路由管理 |
| `/calling/cdr` | 通话记录 |
| `/calling/monitor` | 实时监控 |
| `/calling/monitor-wallboard` | 实时大屏 |
| `/calling/outbound` | 外呼任务 |
| `/calling/dnc` | 禁呼名单 |
| `/calling/report` | 通话报表 |
| `/calling/sla` | 服务水平报表 |
| `/calling/worktime` | 坐席工时 |
| `/calling/summary` | 通话摘要 |
| `/calling/quality` | 录音质检 |
| `/calling/quality-sample` | 质检抽检 |
| `/calling/eval` | 服务评价 |
| `/calling/ticket` | 工单 |
| `/calling/notify` | 站内通知 |
| `/calling/customer` | 客户档案 |
| `/ivr/agent` | 智能体管理 |
| `/ivr/flow` | 流程管理 |
| `/ivr/skill` | 智能体技能 |
| `/ivr/model` | 模型配置 |
| `/ivr/knowledge` | 知识库 |
| `/ivr/variable` | 智能体变量 |
| `/ivr/profile` | 用户画像 |
| `/ivr/prompt` | AI 提示词 |
| `/system/user` | 用户管理 |
| `/system/role` | 角色管理 |
| `/system/menu` | 菜单权限 |
| `/system/org` | 组织机构 |
| `/system/dict` | 字典管理 |
| `/system/param` | 系统参数 |
| `/system/log` | 操作日志 |
| `/system/webhook` | 事件订阅 |
| `/system/monitor-setting` | 监控设置 |

菜单目前是 `src/consts/menu.ts` 的本地静态树，后续接 `/core/menu` 后改后端下发，结构不变。

## 目录

```text
src
├── apis/          # 接口封装，按后端模块划分
├── consts/        # 静态菜单与常量
├── layouts/       # 页面框架
├── router/        # 路由与登录守卫
├── styles/        # 设计变量与全局样式
├── utils/         # 请求、错误处理、登录态
└── views/         # 业务页面
```

## 约定

- 接口统一走 `src/utils/request.ts`，成功码兼容 `0` / `200`；失败统一抛 `ApiError`，页面用 `getErrorMessage` 取提示。
- 颜色、圆角、间距只改 `src/styles/main.less` 里的 `--xf-*` 变量，不在页面里散落魔法值。
- 通用卡片用 `.xf-card`，统一圆角与阴影（不使用毛玻璃/渐变文字），避免每个页面各写一套。
- 规划中但未接后端的页面挂 `views/placeholder`，接入后替换为真实组件。
- 目录与文件命名见内部文档 `docs/46-命名规范.md`（内部文档不在公网仓库）。
