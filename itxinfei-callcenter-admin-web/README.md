# itxinfei-callcenter-admin-web · 心飞呼叫管理端

Vue 3 管理端，负责坐席、技能组、号码池、线路、路由、通话记录、外呼任务和 AI 智能体配置。工程骨架参考 openCallHub，页面与交互按心飞呼叫的业务重写。

## 技术栈

| 组件 | 版本 |
| --- | --- |
| Vue | 3.5.46 |
| Vite | 8.4.1 |
| TypeScript | 6.0.3 |
| ant-design-vue | 4.2.6 |
| Pinia / vue-router | 4.1.0 / 5.6.0 |
| axios / dayjs / Less | 1.21.1 / 1.11.23 / 4.9.1 |
| Node.js | >= 24.16.0 |

## 启动

```powershell
npm ci
npm run dev
# http://localhost:3008
```

`/api` 默认代理到 `http://127.0.0.1:9999`（itxinfei-callcenter-boot 单体模式）。走微服务网关时覆盖代理地址：

```powershell
$env:VITE_PROXY_TARGET = "http://127.0.0.1:9000"
npm run dev
```

也可以写进 `.env.local`：

```text
VITE_PROXY_TARGET=http://127.0.0.1:9000
```

## 接口前缀与认证

SmartCall 单体启动后，控制器实际前缀不是根路径：

| 用途 | 前端 baseURL | 后端实际前缀 |
| --- | --- | --- |
| 业务接口 | `/api/itxinfei-callcenter-aster` | `/itxinfei-callcenter-aster/*` |
| 登录/刷新/登出 | `/api/itxinfei-callcenter-auth` | `/itxinfei-callcenter-auth/*` |

认证头有两个，不能混：

- 登录客户端识别码：`itxinfei-callcenter-auth: Basic base64(clientCode:clientSecret)`，管理端默认 `admin:SCewmm`，来自 `tb_core_client`；生产通过 `VITE_ITXINFEI_CALLCENTER_CLIENT_CODE` / `VITE_ITXINFEI_CALLCENTER_CLIENT_SECRET` 覆盖，不要依赖默认值；
- 业务 Token：`Authorization: itxinfei-callcenter <accessToken>`，`itxinfei-callcenter` 是响应里的 `tokenType`；
- 原 `Authorization: Bearer <token>` 写法在 itxinfei-callcenter 鉴权下不生效，会全部 401。

## 构建

```powershell
npm run build      # vue-tsc --noEmit && vite build
npm run type-check # 只做类型检查
npm run format     # Prettier 格式化 src/
```

构建产物在 `dist/`。生产环境用 Nginx 托管静态文件并反向代理 `/api`，不要把 Vite 预览服务直接对外。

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
- 通用卡片用 `.xf-card`，玻璃质感、统一圆角与阴影，避免每个页面各写一套。
- 规划中但未接后端的页面挂 `views/placeholder`，接入后替换为真实组件。
- 目录与文件命名见内部文档 `docs/46-命名规范.md`（内部文档不在公网仓库）。
