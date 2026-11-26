# 心飞呼叫 · 设计规范

> 本文件是唯一视觉依据。改样式先看这里，与代码冲突时以本文件为准；改规范同时改 `xfhj-admin-web/src/styles/main.less` 的变量。
> Token 定义处：`xfhj-admin-web/src/styles/main.less`（`:root` 段）。守卫：`xfhj-admin-web/stylelint.config.mjs`。

## 1. Colors · 色彩

| 用途 | 变量 | 值 | 说明 |
| --- | --- | --- | --- |
| 品牌主色 | `--xf-primary` | `#2f6bff` | 主按钮、选中态、链接、图表主线 |
| 主色悬停 | `--xf-primary-hover` | `#4d80ff` | hover / focus |
| 页面底色 | `--xf-bg` | `#f5f7fb` | 只用于页面背景 |
| 卡片面 | `--xf-surface` | `#ffffff` | 表格、卡片、抽屉、弹层 |
| 分割线 | `--xf-border` | `rgba(15,23,42,.08)` | 1px，不要用更深的线 |
| 主文字 | `--xf-text-1` | `#0f172a` | 标题、关键数值 |
| 次文字 | `--xf-text-2` | `#475569` | 正文、表头 |
| 辅助文字 | `--xf-text-3` | `#94a3b8` | 说明、占位、单位 |

派生色（状态）只允许语义色，不允许自创：成功 `#16a34a`、警告 `#d97706`、危险 `#dc2626`、信息 `#2f6bff`。全部走 ant 的 `color`/`status` 参数，不在模板里写十六进制。

**纯色优先。** 禁止渐变背景、渐变文字、紫蓝渐变按钮；禁止半透明毛玻璃（`backdrop-filter`）；禁止用阴影伪造层次。

## 2. 间距

4 的倍数；页面级只用三档：

| 档 | 值 | 用法 |
| --- | --- | --- |
| 紧凑 | `8px` | 行内元素、按钮组内部、标签与文字 |
| 标准 | `12px` | 卡片内元素间距、表格上下留白、工具栏 gap |
| 区块 | `24px` | 卡片之间、区块之间、页面左右边距 |
| 大区块 | `36px` | 页面标题与内容之间、分节之间 |

变量：`--xf-gap`（12）、`--xf-gap-lg`（24）。6/10/14/18/30 这类中间值一律不用。

## 3. 圆角与阴影

| 用途 | 变量 | 值 |
| --- | --- | --- |
| 卡片、弹层 | `--xf-radius` | `12px` |
| 输入框、按钮、标签 | `--xf-radius-sm` | `8px` |
| 头像、圆形图标底 | — | `50%` |

阴影只有一档：`--xf-shadow` = `0 8px 24px rgba(15,23,42,.06)`，只给浮层和抽屉，不给普通卡片。

## 4. Typography · 字号

| 层级 | 字号 / 行高 | 字重 |
| --- | --- | --- |
| 页面标题 | 20 / 28 | 600 |
| 区块标题 | 16 / 24 | 600 |
| 正文 | 14 / 22 | 400 |
| 表格与表单 | 14 / 22 | 400 |
| 说明文字 | 13 / 20 | 400 |
| 辅助与占位 | 12 / 18 | 400 |
| 数值强调 | 24 / 32，`tabular-nums` | 600 |

字体：系统栈，不引入网络字体。数字列右对齐并开 `font-variant-numeric: tabular-nums`。

## 5. Components · 组件规范

- **卡片**：`.xf-card` 纯白底 + 1px 边框 + 12px 圆角 + 24px 内边距，无阴影。全站卡片只有这一种。
- **工具栏**：`.xf-toolbar` 为全站标准；存量页面沿用的 `.toolbar` 由 `main.less` 提供 flex 底座（`display:flex` + 居中 + `gap` + 换行）。页面只补自己的差异（如右置按钮用 `.toolbar__right { margin-left: auto }`），不要重复写 `display:flex`——少写一个就会退化成 block，主操作按钮会掉到第二行。
- **表格**：表头 `--xf-text-2`、14px；行高 44px；空态用 `.xf-empty` 插画版，窄容器用 `.xf-empty--compact`。
- **表单**：标签右对齐或顶对齐二选一，全站统一顶对齐；必填用 `*`，不用红色星号以外的标记。
- **状态徽标**：只用 `a-tag` 的 `color` 语义色，文字两字以内（启用/停用/在线/离线），不做呼吸灯、不做闪烁圆点。
- **图标**：业务模块用 `docs/images/brand/icons/` 的 PNG（18px）；操作按钮用 `@ant-design/icons-vue`；禁止 emoji 当图标。
- **按钮文案**：全站一个动作一个词——保存、删除、启用、停用、导出、查询、重置。不混用「确定/提交/确认」。

## 6. 五态

每个列表页必须给齐：空态、加载态（骨架或 spin）、错误态（可重试）、超长文本（省略 + tooltip）、超多数据（分页或虚拟滚动）。缺一不算完成。

**能力缺失也是态**：依赖外部服务（大模型、SIP、短信）未配置时，页面必须给可执行的配置引导，不能显示空列表让用户以为坏了。AI 相关页统一读 `GET /xfhj-aster/model/ai-status`，`configured=false` 时提示填哪个变量、重启即生效，并明确说明哪些功能不受影响。

## 7. 布局

- 侧栏为抽屉：默认收起、不占位，点左上角按钮滑出 220px，点遮罩或菜单项自动收回。抽屉是 `position: fixed` 的原生 `<aside>`，**不要用 `a-layout-sider`**（它按 `collapsed-width` 写内联宽度，收起时会与抽屉动画打架）。
- 二级页统一页头：标题 20/28 + 面包屑 `工作台 / 分组 / 当前页`，由 `BasicLayout` 按 `route.meta.title` 自动渲染；页面自己已有页头的（如租户后台），在该路由 `meta` 上标 `selfHeader: true` 跳过。
- 内容区最大宽度 1600px 居中，页面内边距 24px。
- 断点：`≤900px` 单列 + 抽屉；`≤420px` 隐藏租户标签。窄屏筛选行必须能换行（`.toolbar` 全局兜底 `flex-wrap: wrap`），不允许整页横向滚动。

## 8. 禁止清单

裸色值与裸间距（必须 `var(--*)`）、`!important`、`:deep()` 新增穿透、模板内联 `style="..."`、卡片套卡片超过两层、左侧彩色竖条当强调、所有元素同一圆角、编造数据冒充真实、emoji 图标、渐变与毛玻璃。

## 9. 校验

```powershell
cd D:\MyCode\xfhj\xfhj-admin-web
npx stylelint "src/**/*.{vue,less}"
npx vue-tsc --noEmit
```

迁移期 `stylelint.config.mjs` 里两处 severity 为 `warning`，违规清零后改 `error`。守卫已可跑（`stylelint@18 + stylelint-less@5 + postcss-html`，`.vue` 走 `postcss-html` 语法）。当前存量 159 条 warning（裸色、裸间距、`!important`），按页面分批迁移，禁止顺手全局重排。

桌面 1440 与手机 390 两个宽度各截一张，看过再交付。

## 10. 已知待清理（按页面分批）

| 页面 | 问题 | 优先级 |
| --- | --- | --- |
| `views/ivr/knowledge/index.vue` | 19 处内联样式 | P1 |
| `components/SkillRuleEditor.vue` | 12 处内联样式 | P1 |
| `views/calling/outbound/index.vue` | 11 处内联样式（表格列宽已收口） | P1 |
| `styles/main.less` `.toolbar` | 缺 `display:flex` 导致模型配置页主按钮掉行 | 已修 |
| `styles/main.less` `.xf-card` | 毛玻璃已改纯白、阴影已去掉 | 已修 |
| `layouts/BasicLayout.vue` | 已去 `!important`、毛玻璃、字面量色；侧栏改原生 `<aside>` 抽屉 | 已修 |
