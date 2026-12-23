# 后台前端改动须知

改这个目录里的任何界面之前，先读仓库根的 `DESIGN.md` 第 11 节（后台体验约定 · 冻结）与 `docs/21-后台体验优化计划.md`。以下几条是用户已拍板的，不要改回去：

- 工作台欢迎区由顶栏（`layouts/BasicLayout.vue`）渲染，`views/dashboard/index.vue` 只通过 `useDashboardHero` 同步状态，不要在页内再加一份。
- 内容区 padding 16、顶栏左右 16、卡片内边距 16、区块间距 12，不要回退成 24。
- 侧栏字号 15，保留「收起侧栏」，不加回「常用」，不做顶部 mega-menu。
- 页内不放重复一级大标题，靠面包屑最后一段定位；面包屑是「一级分组 / 页面名」两段，不要在前面加「工作台」。
- 状态色只从 `src/consts/status.ts` 取，页面不再自写 `STATUS_COLOR`；「停用/离线/已结束」用灰，红只给故障与危险动作；坐席「话后处理」是橙不是紫。
- 术语：坐席（值显示工号）、分机、线路、号码、技能组队列；不要再用「中继」指线路。
- 列表统一 `size="small"`；操作列固定右侧，直出最多 2 个，其余进「更多」；删除单独靠右。
- 表格 `scroll.x` 之和不超过内容区宽度（1440 下约 1168），不允许卡片里再套一条横向滚动条；挤不下就砍次要列或用省略 + tooltip。
- 窄屏（≤900）筛选默认收起：首行固定「筛选 / 查询 / 主操作」，字段包在 `v-if="!isMobile || filtersOpen"`，问号说明按钮触屏不显示，导出与刷新只留图标（带 `aria-label`）；窄屏工具条规则只写在 `main.less`。
- Toast 写「动词 + 对象 + 结果」，不写「已删除」「已保存」这种没有信息量的句子。
- 页面说明不要整条蓝色 `a-alert` 压列表：用工具条左侧 `?`（`.xf-help` + tooltip），或依赖 `main.less` 里已收成灰字的 `.ant-alert-info`。
- 桌面 1440 工具条必须一行收下：放不下先缩字段宽度或把次要按钮退成图标（带 `aria-label` 与 tooltip），不允许「重置」独自换行。
- 坐席数出现三处（工作台、坐席工作台、实时监控）时必须标「全域 / 本租户」，否则数字对不上会被当成 bug。
- 弹窗宽度只有 480（确认/≤4 字段）和 640（常规表单）两档；超过 8 个字段、带表格/名单、详情长文改用抽屉（480/640/720），底部按钮放 `#footer` 的 `.xf-drawer-footer`，不要再出现 560/820/860 中间值。
- 删除、移出、重置、强制挂断、启动外呼、结束任务、停用租户必须走 `utils/confirm.ts` 的 `confirmAction`：480 宽居中，按钮用动作词，正文写后果，不能只弹一句「确定吗」。
- 手机（≤575）抽屉/弹窗里的栅格自动折成单列，不要硬塞两列。
- 工作台不要加「快捷操作」块：左侧导航已覆盖，用户明确说过没用。

提交前跑：

```bash
npx vue-tsc --noEmit
npm run lint:ui
npm run build
```

## UI 硬约束（全局注入）

> 本节由 agent-kit/init-project.ps1 从 ~/.aiglobal/.rulesync/rules/CLAUDE.md 第 7、8 节注入。
> 改规则请改真源后重新分发，不要手改本节。工具链：~/.aiglobal/ui-kit/（体检 audit.py、安装 init.ps1）。

### UI 硬约束（细则）
设计 skill 只定视觉方向，替代不了三条铁律；多套设计理念在场以项目根 `DESIGN.md` 为准；同一任务只用一个显式 `/` 调用的设计 skill。

#### 7.1 三条铁律
1. 只用 token 不写字面量：颜色 `var(--brand)`、间距 `var(--space-4)`、圆角 `var(--radius-md)`；禁裸 `#F74346`/`padding: 18px`/`border-radius: 10px`，禁模板 `style="..."`。例外：token 定义文件（`tokens.*`/`variables.*`/`theme/*`/`src/style(s)/`）允许字面量。
2. 不跟组件库打架：TDesign 覆盖 `--td-*`、Element Plus 覆盖 `--el-*`；禁新增 `:deep()` 与 `!important`，组件不够用就在项目内包一层。
3. 先规范后页面：项目根没 `DESIGN.md` 先建，没规范不许写页面。

#### 7.2–7.3 动笔前后
动手前：读项目根 `DESIGN.md`（没有先 `pwsh ~/.aiglobal/ui-kit/init.ps1` 生成），体检 `audit.py` 得分 <60 只改当前这屏禁全局重构。写完必查：`npm run ui:check`（守卫配置 `stylelint.ui-guard.*`，按存量基线比较）本次新增裸值与 `!important` 为 0；五态齐全（空/加载/错误/超长/超多）；同一动作全站一个名字；playwright 截桌面+手机各一张看过再交付。

#### 7.4 AI 味禁止清单
渐变文字、紫蓝渐变按钮、毛玻璃、emoji 当图标、假状态徽章与闪烁小圆点、卡片套卡片超两层、左侧彩色竖条当强调、所有元素同一圆角、编造数据、「现代化/简洁/优雅」空话、「以上就是…」式结尾。

#### 7.5–7.7 布局与居中硬约束
断点看 `window.innerWidth`（Win11 150% 缩放下 1920 物理屏只有 1280 CSS 宽）；`>=1280` 侧栏完整常显。布局链每层可收缩（flex `flex: 1 1 0; min-width: 0`，grid `repeat(n, minmax(0,1fr))`）。表格先做列宽预算，超预算按「合并副字段→下沉抽屉→减列」处理，禁文字截断与横向滚动甩操作列；`el-table` 操作列不默认 `fixed="right"`。验收四档 1280/1366/1440/1920 × 125%/150% 缩放：`scrollWidth <= innerWidth`、`table.scrollWidth === table.clientWidth`；FAIL 不许交付（门禁 `layout-gate/audit.mjs`）。弹窗正文 `.ant-modal-body { overflow-x: clip }`，禁只用 `overflow: hidden` 罩溢出。
整屏分栏两栏各自独立居中（flex/grid），禁 `position: absolute` 硬顶坐标、禁写死 `height: 440px`（用 min-height + 自适应），居中容器外包 `margin-block: auto` 内层；验收 Playwright 量内容块中心 = 栏中心，误差 ≤2px，四档都量。模板复制到新项目必须重新量（事故留档：心飞呼叫左栏空 470px、心飞权限表单偏低 40px）。完整代码模板与案例见 `frontend.md`「整屏页与分栏页必须真居中」。

### 8. 冻结快照
改 pom 版本、支付接入、中间件镜像 tag 前：读 `~/.aiglobal/.rulesync/rules/版本基线.md`（全局规则目录，含支付技术栈锁定），按指针到 `D:\MyCode\部署手册-中间件与数据.md` §2/§2.3 实测，不凭记忆、不按其他组件版本号类推。改完跑 sync-rules.ps1 分发。

# 9. 双形态同步（微服务 ↔ 单体）
心飞物流TMS 有两套部署形态：微服务版（`D:\MyCode\itxinfei-logistics`，11 服务 + 网关 8760）与单体版（`D:\MyCode\itxinfei-logistics-monolith`，单进程 8080）。**微服务新增的每一个功能，单体版必须有同等能力；两边只允许差部署形态，不允许差功能。**

动手细节读同目录 `monolith.md`（BFF 类名前缀、配置类排除、页面入口、网关前缀、三端产物构建），同步后按其中「验收」逐项跑，缺一项算没做完。

## 文档入口（全局注入）

> 若项目根存在 `.ai/ENTRY.md`，开工前先读它：按任务类型给路由表、列禁读史料清单、定冲突裁决顺序（定案 > 规格 > 字典 > 接口 > 代码）。
> 不要遍历 `docs/` 全目录找资料；`docs/需求文档/_archive/`、`docs/new/`、`docs/architecture/` 是史料，禁止作为实现依据。
> 机器可读契约在 `.ai/contracts/`（如 `schema.sql`），按需 grep 定位，不要通读全文。
