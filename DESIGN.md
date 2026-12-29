# 心飞呼叫 · 设计规范

> 本文件是唯一视觉依据。改样式先看这里，与代码冲突时以本文件为准；改规范同时改 `itxinfei-callcenter-admin-web/src/styles/main.less` 的变量。
> Token 定义处：`itxinfei-callcenter-admin-web/src/styles/main.less`（`:root` 段）。守卫：`itxinfei-callcenter-admin-web/stylelint.config.mjs`。

## 1. Colors · 色彩

| 用途 | 变量 | 值 | 说明 |
| --- | --- | --- | --- |
| 品牌主色 | `--xf-primary` | `#2f6bff` | 主按钮、选中态、链接、图表主线 |
| 主色悬停 | `--xf-primary-hover` | `#4d80ff` | hover / focus |
| 选中面 | `--xf-primary-tint` | `#eef3ff` | 菜单、下拉选中项底色 |
| 选中文字 | `--xf-primary-ink` | `#1d4ed8` | 选中项文字，压 tint 后对比度 ≥ 4.5:1 |
| 页面底色 | `--xf-bg` | `#f5f7fb` | 只用于页面背景 |
| 卡片面 | `--xf-surface` | `#ffffff` | 表格、卡片、抽屉、弹层 |
| 分割线 | `--xf-border` | `rgba(15,23,42,.08)` | 1px，不要用更深的线 |
| 主文字 | `--xf-text-1` | `#0f172a` | 标题、关键数值 |
| 次文字 | `--xf-text-2` | `#475569` | 正文、表头 |
| 辅助文字 | `--xf-text-3` | `#64748b` | 说明、占位、单位；白底 4.75:1，12px 也过 AA |
| 反白文字 | `--xf-text-inverse` | `#ffffff` | 主色按钮、深底上的文字 |
| 危险 | `--xf-danger` | `#dc2626` | 删除/停用/出错，白底 4.8:1 |
| 危险底色 | `--xf-danger-tint` | `#fff1f0` | 危险区块的浅底 |
| 警告 | `--xf-warn` | `#d97706` | 待改进、阈值告警 |
| 警告底色 | `--xf-warn-tint` | `#fffbeb` | 警告区块的浅底 |
| 成功 | `--xf-success` | `#16a34a` | 在线、已接通、优秀 |
| 成功底色 | `--xf-success-tint` | `#eefaf3` | 成功区块的浅底 |
| 实色遮罩 | `--xf-overlay-solid` | `#071528` | 登录页等深色底，不用纯黑 |

派生色（状态）只允许语义色，不允许自创：成功 `--xf-success`、警告 `--xf-warn`、危险 `--xf-danger`、信息 `--xf-primary`。全部走组件的语义参数（`el-tag` 的 `type`、`el-alert` 的 `type`、`utils/confirm.ts` 的 `okType`），不在模板里写十六进制。

**纯色优先。** 禁止渐变背景、渐变文字、紫蓝渐变按钮；禁止半透明毛玻璃（`backdrop-filter`）；禁止用阴影伪造层次。

## 2. 间距

4 的倍数；页面级只用这几档：

| 档 | 变量 | 值 | 用法 |
| --- | --- | --- | --- |
| 发丝 | `--xf-gap-hair` | `2px` | 只用于 1px 线的微调、贴边元素 |
| 微间距 | `--xf-gap-2xs` | `4px` | 图标与文字、下拉项之间，不进页面排版 |
| 紧凑 | `--xf-gap-xs` | `8px` | 行内元素、按钮组内部、标签与文字 |
| 标准 | `--xf-gap` | `12px` | 卡片内元素间距、表格上下留白、工具栏 gap |
| 中档 | `--xf-gap-md` | `16px` | 卡片内分组、工具栏与表格之间 |
| 区块 | `--xf-gap-lg` | `24px` | 卡片之间、区块之间 |
| 大区块 | `--xf-gap-xl` | `32px` | 分节之间、大屏留白 |
| 页面留白 | `--xf-gap-2xl` / `--xf-gap-3xl` | `48px` / `64px` | 只给空态、登录页、404 这类整屏留白 |
| 菜单缩进 | `calc(var(--xf-gap-lg) + var(--xf-gap))` | `36px` | 侧栏二级页面项左缩进（24 图标 + 12 间距） |

外壳边距（`.content` 的 padding）固定 `--xf-gap-md` = **16px**：24px 会让侧栏、卡片、表格之间显得松散；卡片内边距同为 `--xf-gap-md` = **16px**（§11 冻结条款），全文统一，不再有第二套口径。

6/10/14/18/20/28/40 这类中间值一律不用：6→8、10→12、14→16、18→16、20→24、28→24、40→48 已按阶梯吸附。**负间距不写**（要抬起用 `transform: translateY(-Npx)` 或调父级 padding）。

## 3. 圆角与阴影

| 用途 | 变量 | 值 |
| --- | --- | --- |
| 卡片、弹层 | `--xf-radius` | `12px` |
| 输入框、按钮、标签 | `--xf-radius-sm` | `8px` |
| 小标签、徽标 | `--xf-radius-xs` | `4px` |
| 胶囊标签、圆形 | `--xf-radius-pill` | `999px` |
| 头像、圆形图标底 | — | `50%` |

阴影只有一档：`--xf-shadow` = `0 8px 24px rgba(15,23,42,.06)`，只给浮层和抽屉，不给普通卡片。

## 4. Typography · 字号

| 层级 | 字号 / 行高 | 字重 |
| --- | --- | --- |
| 页面标题 | 20 / 28 | 600 |
| 区块标题 | 16 / 24 | 600 |
| 正文 | 14 / 22 | 400 |
| 表格与表单 | 14 / 22 | 400 |
| 侧栏导航 | 15 / 22（`--xf-font-nav`） | 500（分组标题 600） |
| 说明文字 | 13 / 20 | 400 |
| 辅助与占位 | 12 / 18 | 400 |
| 数值强调 | 24 / 32，`tabular-nums` | 600 |

字体：系统栈，不引入网络字体。数字列右对齐并开 `font-variant-numeric: tabular-nums`（`main.less` 已对 `.el-table__cell` 与看板数值类全局打开）。

字号只有 12 / 13 / 14 / 15 / 16 / 20 / 24 档：15 只给侧栏导航（`--xf-font-nav`，240px 宽里长中文标签才读得清），其余页面不出现 15；登录页与 404 的数字大屏另用 `--xf-font-2xl`（32）/ `--xf-font-3xl`（40）。18、26、30、34、42 这类中间值一律不用（历史代码已收敛）。CSS 里写 `font-size: 14px` 直接算违规，一律 `font-size: var(--xf-font)`。

## 5. Components · 组件规范

- **卡片**：`.xf-card` 纯白底 + 1px 边框 + 12px 圆角 + 16px 内边距，无阴影。全站卡片只有这一种（内边距口径见 §11，曾误写 24，2026-12-24 统一为 16）。
- **工具栏**：`.xf-toolbar` 为全站标准；存量页面沿用的 `.toolbar` 由 `main.less` 提供 flex 底座（`display:flex` + 居中 + `gap` + 换行）。页面只补自己的差异（如右置按钮用 `.toolbar__right { margin-left: auto }`），不要重复写 `display:flex`——少写一个就会退化成 block，主操作按钮会掉到第二行。
- **表格**：表头 `--xf-text-2`、14px；行高 44px；空态用 `.xf-empty` 插画版，窄容器用 `.xf-empty--compact`。内容列不写死宽度，交给表格按容器弹性分配；固定操作列必须写死像素宽度（90–240）。需要横向滚动时给 `el-table` 加 `main.less` 的 `.xf-table-scroll xf-table-scroll--xNNN`（340/420/640/700/940/1000），纵向限高用原生 `:max-height`，保证 2560 宽屏不被拉成空列、1000 以下窄屏始终贴在可视区右侧。
- **弹窗**：只有两档宽度——`480` 放二次确认、只读短信息和不超过 4 个字段的小表单；`640` 放常规表单（5–8 字段、双列栅格）。超过 8 个字段、带表格/名单、详情长文一律改用抽屉（480 只读 / 640 列表与常规表单 / 720 宽表单与表格），不要再出现 560、700、820、860 这类中间值。抽屉底部按钮放 `#footer` 插槽里的 `.xf-drawer-footer`，不要用 sticky div 压正文。弹窗正文超过一屏时只在 `.el-dialog__body` 内滚动，标题与底部按钮始终可见；正文禁止出现底部横向滚动条：Element Plus 栅格负 gutter 会多出 8px 透明可滚动区，由 `main.less` 的 `overflow-x: clip` 收掉；不要用无限加宽掩盖真实内容溢出。
- **内容型弹层**：表单类仍严格 480 / 640 / 720 三档；只读明细表格最大 `960`——列预算超了先合并从属字段或下沉详情，禁止靠内部横向滚动将就；画布 / 编辑器类用 `min(理想宽度, 96vw)`，不归档。两者移动端一律 `isMobile ? '100%' : 上述宽度`。既有示例：`views/calling/quality-sample/index.vue` 抽检明细（960）、`views/ivr/flow/index.vue` 流程编辑抽屉（`min(1180px, 96vw)`）。
- **表单**：标签右对齐或顶对齐二选一，全站统一顶对齐；必填用 `*`，不用红色星号以外的标记。
- **表单校验**：必填/格式错误必须行内呈现——字段标红 + 下方一条具体提示（`useFieldErrors` 的 `fail(field, msg)`），并自动把第一个错误滚进视野；**禁止只弹顶部 toast**（长表单用户找不到是哪一项）。同一表单一次只标第一个错误，用户改完再提交看下一项。
- **标签输入**：多值文本字段（如知识库关键词 / 疑问词 / 停用词 / 排除正则）统一用 `components/XfTagsInput.vue`；输入以 `,` 或 `，` 结尾即自动入列，回车同样生效。Element Plus 没有 ant-design-vue `:token-separator` 的等价能力，该行为只在这一层封装里实现，页面不要各写一套。
- **状态徽标**：只用 `el-tag` 的 `type` 语义色，文字两字以内（启用/停用/在线/离线），不做呼吸灯、不做闪烁圆点。
- **图标**：业务模块用 `docs/images/brand/icons/` 的 PNG（18px）；操作按钮用 `@element-plus/icons-vue`；禁止 emoji 当图标。
- **按钮文案**：全站一个动作一个词——保存、删除、启用、停用、导出、查询、重置。不混用「确定/提交/确认」。
- **按钮形态**：行内操作（表格/卡片内的文字动作，如编辑/详情/更多）统一用 element-plus 官方的 `link` 属性（2.14.9 起 `type="link"` 已弃用、校验失败会回退成默认按钮）；主操作保持 `primary`，危险动作走 `confirmAction` 二次确认。新增代码不要再写 `type="link"`。
- **导航**：左右结构，常驻左侧栏 240px，**只有两级**（分组 → 页面），不设第三层分区。导航唯一数据源是 `src/consts/menu.ts`，与后端 `tb_core_function` 的 `ITXINFEI_CALLCENTER_CALL_*` 分组一一对应；每个页面都注册了 `type=1` 叶子（呼叫域 `ITXINFEI_CALLCENTER_PAGE_*`、系统域 `SYSTEM_*`），叶子 `perm` 决定可见性——后台「菜单权限」页收回某页授权，侧栏与命令面板同步隐藏，前后台同一份数据，不再各维护一套。**分组自身不挂 perm**，避免「分组码可见但叶子被收回」的错位。当前分组（每组 ≤7 项）：工作台；坐席与技能（6，含坐席排班）；线路与号码（6，含线路供应商）；外呼与触达（5）；记录与报表（5）；质量与服务（4）；IVR 编排（4）；智能体与 AI（4）；组织与账号（4）；系统配置（5）；租户后台（平台专属）。分组 40px 行（18px 模块图标 + 14px 标题 + 折叠箭头），点分组展开其下页面，默认只开当前页所在分组；页面项 34px、14px、左缩进 36px，**必须是 `<RouterLink>` 而不是 button**（要能 Ctrl 点开新标签、能复制地址）。面包屑固定「一级分组 / 页面名」两段，不再出现第三段。侧栏底部「收起侧栏」按钮可把侧栏收成 64px 图标条（点图标展开侧栏并打开该组）。选中态 = `--xf-primary-tint` 底 + `--xf-primary-ink` 文字 + 600 字重；禁止左侧彩色竖条。手机（≤900px）侧栏放不下，改用 240px 抽屉（带搜索、关闭、Esc），分组与页面层级同桌面。
- **品牌标识**：全站只有一个实现 `components/BrandMark.vue`——蓝底方块 28px（登录大图 44px），内部白色图形固定为方块边长的 6/7（28→24、44→38），源图约 14% 透明边靠这个比例吃掉。所有容器（侧栏 `.side__head`、抽屉 `.navdrawer__head`、登录品牌块）用 `display:grid; place-items:center` 精确居中，分隔线一律 `::after` 伪元素——写 `border` 会吃掉内容盒 1px，logo 就会偏 0.5px。品牌块（logo + 「心飞呼叫」）作为一个整体居中，不单独居中 logo。
- **宽度与间距写法**：模板里一律不写 `style="width: ..."`，控件宽度用 `main.less` 的 `.xf-w-80…360` 阶梯，日期范围用 `.xf-w-range`（桌面 330、手机 100%），撑满用 `.xf-w-full`；间距用 `.xf-mb-md` / `.xf-mb-sm` / `.xf-mb-xs` / `.xf-mt-md` / `.xf-my-sm` / `.xf-ml-xs` 等工具类；弹性列用 `.xf-grow-1`、`.xf-min-w-240`、`.xf-max-w-260`。新档位先加到 `main.less`，不要在页面里另起一套。
- **弹窗内滚动**：常规表单留在 `el-dialog` 时加 `class="xf-modal-scroll"`（正文最大 70vh，标题与底部按钮固定）；已经超过 8 个字段的长表单改用 `el-drawer`，不要再靠加宽弹窗解决；不要写 `:body-style`。
- **语义色调**：数据分档（接通率高低、质检等级）用 `.xf-tone-good/warn/bad`，由页面给 `:class`，不在模板里拼 hex 颜色。
- **按下态与焦点**：可点元素在 `:active` 即给反馈（底色切 `--xf-primary-tint`，不靠位移动画），`transition` 只做 150ms 颜色过渡；键盘焦点统一 2px `--xf-primary` 描边（`main.less` 全局 `:focus-visible`）。`prefers-reduced-motion: reduce` 时关掉侧栏宽度滑动与箭头旋转，状态切换仍即时生效。
- **热区**：所有可点元素的最小可点区域 `32×32`；纯图标按钮用 32 的盒子装 16–18 的图标，不靠加大图标补热区。输入框的清除按钮（`.el-input__clear`）与提示条关闭按钮（`.el-alert__closebtn`）由 `main.less` 统一抬到 `24×24` / `32×32`，页面不要各自覆盖。
- **数值强调**：KPI 卡数值 24/32、`tabular-nums`、600；单位与口径说明用 12/13px `--xf-text-3`，不跟数值同色同号。卡片上不放装饰性渐变光斑，靠留白与层级分节。

## 6. 五态

每个列表页必须给齐：空态、加载态（骨架或 spin）、错误态（可重试）、超长文本（省略 + tooltip）、超多数据（分页或虚拟滚动）。缺一不算完成。

**空态分三种说法**（2026-11-27 起全站统一，新增页面照此写）：

1. 接口失败：`xx 暂时取不到，稍后重试` + 「重新加载」——后端挂了不许说成「还没有」。
2. 筛选无结果：`这些条件下没有 xx，换个条件再试` + 「清空筛选」（搜索框用「清空搜索」）。
3. 真没数据：`还没有 xx，<一句这页干什么>` + 「新建第一条 xx」。

三态各自都要给一个能点的下一步，只换文案不给动作等于没说。

**表格内空态不显示插画**：`main.less` 刻意隐藏 `.el-table__empty-block .xf-empty__img`，表格区域的局部空态只保留一行文案 + 动作按钮，插画只用于整页/整卡空态（列表页EmptyState）。审查时不要把表格内无插画当成缺失插画版报上来。

**空单元格写「—」**：列取不到值一律显示「—」，有明确含义的写具体（DID 未绑路由写「未绑定（按号码匹配）」），不许留空白。两个坑：`el-table-column` 一旦写了 `#default` 插槽，同一列上的 `:formatter` 就不再生效（全站已统一用插槽写法，新增列照此办），兜底要写在插槽分支里；空字符串、`null`、数组型时间都要在插槽里显式判——`LocalDateTime` 字段后端常序列化成 `[2026,8,14,11,22,19]`，直接插值就不渲染，统一走 `utils/time.ts` 的 `formatListTime`（列表 `MM-DD HH:mm`）/ `formatFullTime`（详情带秒）；纯空单元格由 `main.less` 的 `.cell:empty::after` 全局补「—」，页面不要每处再写一遍。

**能力缺失也是态**：依赖外部服务（大模型、SIP、短信）未配置时，页面必须给可执行的配置引导，不能显示空列表让用户以为坏了。AI 相关页统一读 `GET /itxinfei-callcenter-aster/model/ai-status`，`configured=false` 时提示填哪个变量、重启即生效，并明确说明哪些功能不受影响。

## 7. 布局

- **外壳铺满，页内才限宽**：`.layout` / `.main` / `.content__inner` 宽度全部 `100%`，**禁止给内容区写 `max-width`**（历史上一行 `max-width:1600px` 让 2560 屏右侧空了 360px）。需要读起来不散的长文、表单页在页面自己的容器里限宽并居中，外壳永远铺满侧栏之外的全部宽度。`npm run build` 末尾的 `scripts/check-shell-width.mjs` 会拦 ≥600px 的外壳上限。
- 侧栏常驻左侧（见 §5）：`240px`，收起态 `64px`，用原生 `<aside>` + `width` 过渡，**不要用组件库的布局侧栏**（它按折叠宽度写内联尺寸，和收起动画、抽屉都会打架）。
- 1px 分隔线一律用 `::after` 伪元素画（`position:absolute` + 1px 宽/高，不参与内容盒），不用 `border` 也不用 `box-shadow: inset`：border 会占掉内容盒的 1px，logo 与表头元素会各差 0.5px 而不居中；box-shadow 又会落进 stylelint 的裸值守卫。
- 二级页不再有页内大标题：位置只由表头面包屑 `工作台 / 分组 / 当前页` 承担（12px，左端与内容区同为 24px），由 `BasicLayout` 按 `route.meta.title` 与菜单结构自动渲染；**相邻同名的层级段自动去重**（`/dashboard` 只出「工作台」一段）。内容区直接从卡片/工具栏开始，禁止在卡片上方再写一层与末段面包屑同名的 `h1`（2026-11-26 起删掉 `.page-head`，之前「面包屑 + 页内 20/28 标题」重复两层）。页面自己必须带大标题的（如租户后台），页内标题用 `h1`，其余页面无页头。
- 内容区默认铺满侧栏之外的剩余宽度（左右各 24px），**不再固定 1600px 居中**；超宽屏（2560）下也不留整块右侧空白。表单、详情等阅读型页面在页内自行限宽（≤960px），列表、看板、工作台必须铺满。
- **工作台欢迎区放顶栏**：`/dashboard` 的问候标题、说明、更新时间与刷新统一进 `.header`（56px），页内不再出现第二张同义欢迎卡；顶栏左侧面包屑在该路由隐藏。刷新函数与更新时间通过 `useDashboardHero` 共享，布局层不得复制工作台的数据请求。
- **宽度链必须能收缩**：`.layout/.main/.content/.content__inner/.xf-page` 每层都带 `min-width:0`；`.main` 用 `flex:1 1 0; width:0`，`.content` 与内容层用 `width:100%; max-width:100%`。网格统一 `repeat(n, minmax(0, 1fr))`，卡片/网格项补 `min-width:0`。任何一层缺收缩约束，超宽内容都会把内容区顶出视口，右侧卡片/操作列被裁掉。
- 断点：`≤900px` 侧栏放不下，改单列 + 抽屉；`≤420px` 隐藏租户标签。窄屏筛选行必须能换行（`.toolbar` 全局兜底 `flex-wrap: wrap`），不允许整页横向滚动。

## 8. 禁止清单

裸色值与裸间距（必须 `var(--*)`）、`!important`、`:deep()` 新增穿透、模板内联 `style="..."`、卡片套卡片超过两层、左侧彩色竖条当强调、所有元素同一圆角、编造数据冒充真实、emoji 图标、渐变与毛玻璃。

## 9. 校验

```powershell
cd D:\MyCode\itxinfei-callcenter\itxinfei-callcenter-admin-web
npx stylelint "src/**/*.{vue,less}"
npx vue-tsc --noEmit
```

`stylelint.config.mjs` 的两处 severity 现为 `error`（存量已清零，不再降级）。守卫已可跑（`stylelint@18 + stylelint-less@5 + postcss-html`，`.vue` 走 `postcss-html` 语法）。裸色、裸间距、`!important` 一律报错；`src/styles/**` 是 token 定义处，放行字面量。

桌面 2560、1440、1024 与手机 390 四个宽度各截一张，看过再交付。每张都要满足 `document.body.scrollWidth <= window.innerWidth`，且最右侧卡片、操作列、按钮完整可见；截图右边缘出现裁切一律不算通过。

改动到的弹窗要在 1707、1024、390 各打开一次：`.el-dialog__body` 不得出现底部横向滚动条，正文最右侧控件不能被切；宽度与表单列数匹配，确认类小弹窗不硬拉成 900。

## 10. 已知待清理（按页面分批）

| 页面 | 问题 | 优先级 |
| --- | --- | --- |
| `views/**` CSS | 161 处字号字面量与 149 处间距字面量全部换 token；6/10/14/18/20/28/40 按阶梯吸附，5 处负间距改掉 | 已修 |
| `stylelint.config.mjs` | 新增 `declaration-property-value-disallowed-list`：`margin/padding/gap/font-size` 出现 px 字面量直接 error（`src/styles` 例外） | 已修 |
| `package.json` | 新增 `lint:ui`（stylelint + `scripts/check-inline-style.mjs` 扫模板 `style="..."`），交付前一条命令同时拦裸值与内联样式 | 已修 |
| `views/**` 模板 | 164 处 `style="width: ..."` 换成 `.xf-w-*` 宽度类，`width:100%` 换 `.xf-w-full`；`margin`/`flex`/`max-width` 换工具类；`body-style` 换 `wrap-class-name` | 已修 |
| `src/softphone/style.css` | 独立话机面板 11/15/26px 收敛到 12/14/24 | 已修 |
| `views/*` CSS | 31 处引用了不存在的 token（`--xf-text-secondary`/`--xf-bg-muted`/`--xf-border-color`/`--xf-fill-color-light`）导致颜色静默失效，已映射到 `--xf-text-2`/`--xf-bg`/`--xf-border` | 已修 |
| `views/*` CSS | 87 处 4/8/12/16/24/32 间距字面量换成 `--xf-gap-*` | 已修 |
| `views/calling/report` | 接通率分档颜色由模板 hex 改为 `.xf-tone-good/warn/bad` 语义类 | 已修 |
| `views/system/menu` | 左侧角色面板 `border-right` 改 `::after` 伪元素（不再吃内容盒 1px） | 已修 |
| `views/calling/*` `views/ivr/*` `views/system/*` `components/*` | 154 处裸色值/裸间距全部收敛到 token（主色 tint、语义色、圆角、间距阶梯） | 已修 |
| `views/*` 表格 | 12 个列表页列宽收口到 ≤1090，1440 下 21 条路由表格内部横向滚动归零（`/ivr/skill` 1080 列宽） | 已修 |
| `styles/main.less` | 提示条关闭按钮 32×32、输入框清除按钮 24×24；空态文案统一「还没有…」 | 已修 |
| `views/calling/cdr/index.vue` | KPI 卡去掉径向渐变光斑；手机端日期范围拆成开始/结束两个输入（原来被截断） | 已修 |
| `views/*` 字号 | 15/26/30px 越界字号收敛到 12/13/14/16/20/24 阶梯 | 已修 |
| `styles/main.less` `.toolbar` | 缺 `display:flex` 导致模型配置页主按钮掉行 | 已修 |
| `styles/main.less` `.xf-card` | 毛玻璃已改纯白、阴影已去掉 | 已修 |
| `layouts/BasicLayout.vue` | 导航回归左右结构：常驻侧栏 + 手机抽屉，拆成 `SideNav` / `NavDrawer` / `NavSettings` | 已修 |
| `layouts/BasicLayout.vue` | 面包屑相邻重复段、表头左内边距 20→24、表头/侧栏分隔线改内阴影（元素精确居中） | 已修 |
| `styles/main.less` | `--xf-text-3` 2.56:1 → `#64748b` 4.75:1；全局键盘焦点环；弹窗正文高度上限 | 已修 |
| `components/SideNav.vue` | 页面项 button → `RouterLink`；品牌图 20→24px；`:active` 按下反馈；减少动效分支 | 已修 |
| `views/calling/*` `views/ivr/*` | 12 个新建弹窗的必填校验从「顶部 toast」改行内标红 + 自动滚动（`composables/useFieldErrors.ts`） | 已修 |
| `consts/menu.ts` | 菜单从三层（分组/分区/页面）压成两级：呼叫域拆成 坐席与技能 / 线路与号码 / 外呼与触达 / 记录与报表 / 质量与服务 等一级分组，面包屑去掉分区段 | 已修 |
| `consts/menu.ts` + `tb_core_function` | 页面叶子化：34 个呼叫页 + 系统域页面注册 `type=1` 叶子（`ITXINFEI_CALLCENTER_PAGE_*` / `SYSTEM_*`），前端逐叶挂 `perm`，后台可按页授权与隐藏；IVR 8 项拆成 IVR 编排 4 + 智能体与 AI 4，系统管理 9 项拆成组织与账号 4 + 系统配置 5；新增「线路供应商」入口；SQL 见 `sql/itxinfei-callcenter-db-menu-pages-20261207.sql` | 已修 |
| `components/BrandMark.vue` | 品牌标识抽成唯一实现（28/44 方块 + 6/7 图形），侧栏、抽屉、登录三处尺寸与居中统一；抽屉头部原左对齐 18px 改为整体居中 | 已修 |
| `components/NavDrawer.vue` | 面板右分隔线由 `border-right` 改 `::after`（原来内容盒 239px，头部偏 0.5px）；关闭按钮改绝对定位不挤占品牌块 | 已修 |
| `views/login/index.vue` | 左栏品牌+文案原来贴顶堆叠（1920×1080 下方空 470px），改内层 `.login__inner` 用 `margin-block:auto` 整体垂直居中；矮屏内容超高时 auto 归零回落顶部，不裁切 | 已修 |
| `styles/main.less` `.xf-card` | 内边距 `--xf-gap-lg`(24) → `--xf-gap-md`(16)，与 §11 冻结条款统一；§2/§49/§5 表述同步订正 | 已修 |

## 11. 后台体验约定（已拍板 · 冻结）

以下条目已由用户拍板，任何 agent 改后台界面都必须遵守；要改先改 `docs/21-后台体验优化计划.md` 并同步本节，不要各自实现一套。

- **工作台欢迎区（hero）归顶栏**：`layouts/BasicLayout.vue` 负责渲染，`views/dashboard/index.vue` 只通过 `useDashboardHero` 同步状态。不要再搬回页内，也不要在页内保留第二份欢迎区。
- **内边距**：内容区 16，顶栏左右 16，保证 hero 与卡片左缘同为 256；卡片内边距 16，区块间距 12。不要回退到 24。
- **侧栏**：字号 15（`--xf-font-nav`），不加回「常用」，不再新增第三级分组；不做顶部 mega-menu。
- **内容区不写死 max-width**，宽屏靠栅格自适应。
- **页内不再放重复一级大标题**：面包屑最后一段承担页面名；面包屑固定为「一级分组 / 页面名」两段，不要在前面加「工作台」，也不要删掉分组段只留页面名。租户后台页的 `page-head` 已删除，不要加回。
- **状态色板唯一来源** `src/consts/status.ts`：绿=启用/在线/成功，蓝=进行中/通话中，橙=待开始/待处理，灰=停用/离线/已结束，红=失败/异常/危险动作。页面禁止各自再写 `STATUS_COLOR`，也不要把「停用」标红；坐席 4（话后处理）是橙，不是紫。
- **术语**：坐席（值显示工号）、分机（SIP 端点只在绑定场景出现）、线路、号码、技能组队列。同一个东西全站只用一种叫法，不再用「中继」指线路。
- **列表工艺**：全站列表 `size="small"` 统一行高，新增页面照抄；操作列固定右侧，直出最多 2 个动作，其余进「更多」；删除单独靠右；筛选控件带 label。
- **表格不出内部横向滚动**：列宽之和不得超过内容区宽度（1440 下约 1168），宁可砍次要列或让文本省略 + tooltip，也不要在卡片里再套一条横向滚动条。
- **窄屏（≤900）筛选默认收起**：工具条首行固定「筛选（带 FilterOutlined）/ 查询 / 主操作」，字段包在 `v-if="!isMobile || filtersOpen"` 里，点「筛选」才展开；问号说明按钮触屏不显示；导出、刷新退化为图标并带 `aria-label`。全局 `.toolbar` 的窄屏规则在 `main.less`，页面不要各写一套。
- **提示文案**：Toast 用「动词 + 对象 + 结果」，例如「已删除坐席 MT0001」，禁止只写「已删除」「已保存」。
- **说明文字不再占横幅**：页面级说明用工具条左侧 `?`（`.xf-help` + `el-tooltip`）或一行灰色 note（`.xf-card .el-alert--info` 已收成无底色灰字），不要整条蓝色 `el-alert` 压在列表上方。
- **工具条一行内收得下**：桌面 1440 下整条工具条（含字段、查询、主操作）必须同一行；放不下时先缩字段宽度或把次要按钮退化为图标（带 `aria-label` 与 tooltip），不要留下「重置」独占一行。
- **统计口径要标范围**：工作台、坐席工作台、实时监控都出现坐席数时，必须写清「全域」还是「本租户」（卡片副标题或脚注），不允许只写「在线 / 总数」让三页数字看起来互相打架。
- **危险操作必须二次确认**：删除、移出成员、重置密码/分机、强制挂断、启动外呼、结束任务、停用租户这类会在后端产生不可逆结果或真实外呼的动作，统一走 `utils/confirm.ts` 的 `confirmAction`：480 宽、居中、`取消` + 动作词按钮（删除/移出/重置/挂断/启动/结束），危险动作用红色确认键；标题写清对象，正文写清后果，禁止「确定要继续吗」这种没有信息量的确认。
- **手机上的表单只有一列**：≤575px 时抽屉/弹窗里的 `el-row` 栅格全部折成单列（`main.less` 全局规则），不在 390 宽里硬塞两三列输入框。
- **工作台结构四段**：概览条 6 格（分隔线用 `::after`，整格可点）→ 图表行（今日通话构成 `1.5fr` ＋ 坐席状态 `1fr`）→ 今日 24 小时通话分布（整宽，24 根柱、柱内已接听/未接听堆叠、刻度每 3 小时、柱高按当日峰值归一）→ 实时三卡（会话阶段 / 队列负载 / 资源配置，`repeat(3, minmax(0,1fr))`）→ 线路运行、最近通话、租户用量各占整宽。同一行的卡片 top 与 height 必须一致，靠 `display:grid` + `align-items:stretch` 保证，不要让每张卡自己攒高度。手机宽（≤900）隐藏柱顶数字、图例转成一行、卡片头允许折行，避免 24 个数字挤成一片。
- **工作台只画算得出的图**：通话构成、坐席五态、AI 分流、会话阶段分布、队列可用比例都用现有接口字段算；会话逐条明细留在实时监控页（§6 已定），小时趋势要等后端补 `GROUP BY HOUR(call_time)` 再加，不许前端抽样凑数。
- **工作台数字列右对齐**：线路运行、租户用量里的计数与时长列 `align: right` + `tabular-nums`，文字列左对齐。
- **刷新不遮内容**：轮询（工作台 15s / 监控 10s / 坐席工作台 8s）与手动刷新都静默替换数据，不整页 `v-loading`、不整表压暗，只有首屏还没数据时才转圈；表格 loading 已全局收敛成右上角小指示（`main.less` 里把 `.el-loading-mask` 的遮罩改成透明）；刷新失败保留旧数据，只在顶部 note 说明。**禁止**再写 `loading = true` 后清空列表。
- 改完必跑 `npx vue-tsc --noEmit`、`npm run lint:ui`、`npm run build`，并截 1440 / 390 各一张存 `shots`。

细则与逐条清单见 `docs/21-后台体验优化计划.md`。