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
设计 skill（design-taste-frontend / baoyu-design 等）只定视觉方向，替代不了下面三条铁律；多套设计理念在场时以项目根 `DESIGN.md` 为准。impeccable / hallmark / ui-ux-pro-max 显式 `/` 调用，同一任务只用一个。

#### 7.1 三条铁律（不可协商）
1. 只用 token，不写字面量：颜色 `var(--brand)`、间距 `var(--space-4)`、圆角 `var(--radius-md)`。禁止裸 `#F74346`、`padding: 18px`、`border-radius: 10px`，禁止模板里写 `style="..."`。**例外：token 定义文件本身（`tokens.*`、`variables.*`、`theme/*`、`src/style(s)/`）允许字面量**，与 stylelint 守卫的放行范围一致。
2. 不跟组件库打架：TDesign 覆盖 `--td-*`、Element Plus 覆盖 `--el-*`；禁止新增 `:deep()` 穿透和 `!important`。组件不满足需求就在项目内包一层，不在页面里硬压。
3. 先规范后页面：项目根没有 `DESIGN.md` 就先建，没有规范不许写页面。

#### 7.2 动手前 30 秒
- 读项目根 `DESIGN.md`；不存在就 `pwsh ~/.aiglobal/ui-kit/init.ps1 -Project <项目路径>` 生成骨架。
- 体检：`python ~/.aiglobal/ui-kit/audit.py <项目路径>`；得分 <60 说明存量脏，只改当前这一屏，禁止顺手全局重构。

#### 7.3 写完必查
- `npx stylelint "src/**/*.{vue,less}"`：本次新增的裸值与 `!important` 必须为 0。
- 五态齐全：空态、加载态、错误态、超长文本、超多数据。
- 同一动作全站一个名字（「保存」就是「保存」，不混「确定/提交/确认」）。
- playwright 截桌面 + 手机宽度各一张，看过再交付。

#### 7.4 AI 味禁止清单
渐变文字、紫蓝渐变按钮、毛玻璃、emoji 当图标、假状态徽章与闪烁小圆点、卡片套卡片超过两层、左侧彩色竖条当强调、所有元素同一个圆角、编造数据冒充真实、「现代化/简洁/优雅」空话、「以上就是…」式结尾。

#### 7.5 自适应布局（防右侧裁切）
- 断点看 CSS 视口 `window.innerWidth`，不认显示器物理分辨率。Win11 150% 缩放下 1920 物理屏只有 1280 CSS 宽，别按物理分辨率判断。
- `>=1280` 侧栏菜单必须完整常显，只有 `<1280` 才允许折叠成图标栏且汉堡可手动展开。禁止为表格挤掉导航。
- 布局链每层都能收缩：flex 主列 `flex: 1 1 0; width: 0; min-width: 0; max-width: 100%`；内容区与页面根 `width: 100%; max-width: 100%; min-width: 0`。
- grid 一律 `repeat(n, minmax(0, 1fr))`；grid/flex 子项补 `min-width: 0`。
- 表格先做列宽预算：各列 min-width 之和 + 单元格 padding + 边框 ≤ 最小支持视口下的内容区宽。超预算按顺序处理：合并从属字段为双行主副信息 → 下沉详情抽屉 → 减列。禁止把列压到文字截断，禁止靠横向滚动把操作列甩出屏幕。
- `el-table` 每列 min-width 是硬下限，总和超了照样溢出；操作列不默认 `fixed="right"`（会盖住下方列）。
- 验收按 1280 / 1366 / 1440 / 1920 四档，各看 125% / 150% 缩放：`document.body.scrollWidth <= window.innerWidth`；`table.scrollWidth === table.clientWidth`；最后一列右边界不超出容器；表头不换行、无隐藏列。截图右边缘裁切或被按钮遮挡一律不算通过。
- 门禁：`node "$HOME/.aiglobal/ui-kit/layout-gate/audit.mjs" --config ui-layout.json`，FAIL 不许交付。
- 弹窗正文禁止底部横向滚动条：`.ant-modal-body { overflow-x: clip }`。弹窗宽度按内容分级，不要为消滚动条一味加宽。
- 禁止只用 `overflow: hidden` 罩溢出，先修宽度链，罩只能兜底。

#### 7.6 样式与组件守卫（存量基线）
- stylelint 只抓裸色、裸 px、裸字号、圆角、间距、`!important`，违规按「文件 + 规则 + 该行声明」生成指纹，基线内放行，新增即失败。
- 范式内联 `style=` 与直写 `<el-table>` 的数量只降不升，能复用列表组件就走组件。
- 基线是债务清单不是许可证：清一页下调一次；禁止用 `--update-baseline` 把新违规洗成存量。

#### 7.7 整屏页垂直居中（登录 / 404 / 空态）
- 全屏分栏（左品牌右表单）时两栏各自独立居中：栏内内容用 flex/grid 居中（`justify-content: center` 或 `place-self: center`）。
- 禁止 `position: absolute` 硬顶坐标（`top: 44%; margin-top: -100px` 这类）——字号或内容一变就偏。
- 内容块写 `min-height` + 自适应，禁止写死 `height: 440px`——多租户、验证码、语言切换任何开关打开就会溢出被裁。
- 居中容器外面再包一层 `margin-block: auto` 的内层：空间为正自动均分居中，为负回落顶部，不会被裁。
- 矮屏 `@media (max-height: 760px)` 收紧间距与装饰，不缩字号。
- 验收：Playwright 量 `getBoundingClientRect()`，内容块中心 = 所属栏中心，误差 ≤ 2px；1920×1080 / 1440×900 / 1366×768 / 390×844 四档都量，「看着还行」不算过。
- 模板复制到新项目必须重新量（事故留档：心飞呼叫左栏内容下空 470px；xfqx 表单偏低 40px 且内容一多就溢出）。
- 代码模板（flex/grid 居中 less 示例、分栏背景图写法、矮屏收紧）与完整事故案例见 `R\frontend.md`「整屏页与分栏页必须真居中」；本节是注入项目层的验收铁律，两处口径一致，详规以 frontend.md 为准。

### 8. 冻结快照（支付技术栈锁定 + 版本基线指针）
改 pom 版本、改支付接入、改中间件镜像 tag 前：先读 `~/.aiglobal/.rulesync/rules/版本基线.md`（全局规则目录，含支付技术栈锁定），按其中的指针到 `D:\MyCode\部署手册-中间件与数据.md` §2 / §2.3 实测，不凭记忆、不按其他组件版本号类推。改完跑 `sync-rules.ps1` 分发。
