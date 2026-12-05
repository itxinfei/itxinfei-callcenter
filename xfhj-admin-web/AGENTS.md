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

> 本节由 agent-kit/init-project.ps1 从 ~/.aiglobal/.rulesync/rules/CLAUDE.md 第 7 节注入。
> 改规则请改真源后重新分发，不要手改本节。工具链：~/.aiglobal/ui-kit/（体检 audit.py、安装 init.ps1）。

### UI 硬约束（细则）

#### 7.1 三条铁律（不可协商）
1. **只用 token，不写字面量**：颜色用 `var(--brand)`、间距用 `var(--space-4)`、圆角用 `var(--radius-md)`。禁止裸 `#F74346`、`padding: 18px`、`border-radius: 10px`，禁止模板里写 `style="..."`。
2. **不跟组件库打架**：改主题只改组件库自己的变量（TDesign `--td-*`、Element Plus `--el-*`）；禁止新增 `:deep()` 穿透，禁止 `!important`。组件不满足需求就在项目内包一层，不在页面里硬压。
3. **先规范后页面**：项目根没有 `DESIGN.md` 就先建，且以它为准；没有规范不许开始写页面。

#### 7.2 动手前 30 秒
- 读项目根 `DESIGN.md`（色彩/间距/圆角/字号/组件规范）；不存在就 `pwsh ~/.aiglobal/ui-kit/init.ps1 -Project <项目路径>` 生成骨架。
- 体检存量：`python ~/.aiglobal/ui-kit/audit.py <项目路径>`（扫全部 `--scan D:\MyCode`）。得分 <60 说明存量脏，只改当前这一屏，禁止顺手全局重构。

#### 7.3 写完必查
- `npx stylelint "src/**/*.{vue,less}"`：本次新增的裸值与 `!important` 必须为 0。
- 五态齐全：空态、加载态、错误态、超长文本、超多数据。
- 同一动作全站只有一个名字（"保存"就是"保存"，不混"确定/提交/确认"）。
- 截图自查：playwright 截桌面 + 手机宽度各一张，看过再交付。

#### 7.4 禁止清单（AI 味来源）
渐变文字、紫蓝渐变按钮、毛玻璃、emoji 当图标、假状态徽章与闪烁小圆点、卡片套卡片超过两层、左侧彩色竖条当强调、所有元素同一个圆角、编造数据冒充真实、"现代化/简洁/优雅"这类空话、"以上就是…"式结尾。

#### 7.5 设计 skill 的定位
- `design-taste-frontend` 定视觉方向、`/baoyu-design` 出 HTML 原型、`/ui-ux-pro-max` 查配色字体、`playwright` 截图验收 —— 都是"怎么更好看"的辅助。
- 它们**不能替代** 7.1 的铁律与 lint 守卫；多套设计理念在场时一律以 `DESIGN.md` 为准。
- `impeccable`、`hallmark`、`ui-ux-pro-max` 保持显式 `/` 调用，同一任务只用一个。

#### 7.6 自适应布局（防右侧裁切）
- 断点只认 CSS 视口 `window.innerWidth`，不认显示器物理分辨率或截图像素宽。Windows 150% 缩放下 1920 物理屏只有 1280 CSS 宽；把 1366 当"笔记本宽度"会让这类机器全部误判成窄屏。
- 侧栏/菜单默认常显：`>=1280` 必须保留完整菜单，只有 `<1280` 才允许自动折叠成图标栏，且汉堡可手动展开。禁止用"1280–1365 自动折叠"给表格腾位置，那只是把表格溢出换成导航消失。
- 布局链每层都要能收缩：flex 主列写 `flex: 1 1 0; width: 0; min-width: 0; max-width: 100%`；内容区与页面根写 `width: 100%; max-width: 100%; min-width: 0`。
- grid 一律用 `repeat(n, minmax(0, 1fr))`；grid/flex 子项补 `min-width: 0`，禁止子项按内容最小宽度把整页顶宽。
- 表格先做列宽预算：`Σ(min-width) + 左右单元格 padding + 边框 <= 最小支持视口下的内容区宽度`。超预算按顺序处理：合并从属字段为双行主副信息 → 下沉到详情抽屉 → 减列；禁止把列压到文字截断，禁止靠横向滚动把操作列甩到屏幕外。
- `el-table` 的 `width: 100%` 只表示跟随容器；每列 `min-width` 是硬下限，总和超了照样溢出。操作列不要默认 `fixed="right"`，它会盖住下方列；先消掉溢出，确实需要横向滚动时才固定。
- 验收按 CSS 视口量 1280、1366、1440、1920，并各看 125%/150% 缩放：`document.body.scrollWidth <= window.innerWidth`；侧栏宽度是否符合断点；`table.scrollWidth === table.clientWidth`；最后一列右边界不超出容器；表头不换行、无隐藏列。截图右边缘裁切或被按钮遮挡一律不算通过。
- 自动门禁：`node "$HOME/.aiglobal/ui-kit/layout-gate/audit.mjs" --config ui-layout.json`，有 FAIL 不许交付；`--inject-overflow` 只用于自检门禁是否真的能抓到溢出。配置、自检、自动登录见 `$HOME/.aiglobal/ui-kit/layout-gate/README.md`。
- 弹窗正文禁止底部横向滚动条：`.ant-modal-body { overflow-x: clip }` 收掉 Ant 栅格负 gutter 的 8px 透明溢出；弹窗宽度按内容分级（480–560 确认/简单 2×2，560–720 常规双列，820–960 复杂表单），不要为消滚动条一味加宽。
- 禁止只靠 `overflow: hidden` 遮住溢出；先修宽度链，遮罩只能兜底。

#### 7.7 样式与组件守卫（存量基线）
- 已有项目先接"存量基线"：stylelint 只抓裸色、裸 px、裸字号、圆角、间距、`!important`，违规按"文件 + 规则 + 该行声明文本"生成指纹，基线内放行，新增即失败。
- 同时统计模板内联 `style=` 与直写 `<el-table>` 的文件数/处数，只降不升；能复用列表组件就走组件，不在页面里各拼一套工具栏和表格。
- 基线是债务清单，不是许可证：清一页下调一次；禁止用 `--update-baseline` / `ui:baseline` 把新违规洗成存量。
- 交付前同时跑布局门禁与样式守卫：任一 FAIL 都不算完成。没有现成脚本时，用 `~/.aiglobal/ui-kit/init.ps1` 生成配置，再补基线比较。

#### 7.8 整屏页与分栏页的垂直居中（登录 / 404 / 空态）
- 全屏分栏（左品牌右表单）时，两栏各自独立居中：栏内内容用 flex/grid 居中（`justify-content: center` 或 `place-self: center`）。**禁止**用 `position: absolute; top: 44%; margin-top: -100px`、`left: 80%; margin: -180px 0 0 -160px` 这类硬顶坐标手动对位，字号或内容一变就偏。
- 内容块高度写 `min-height` + 自适应，**禁止写死** `height: 440px`：多租户、验证码、语言切换任何一个开关打开就会溢出被裁。
- 居中容器外面再包一层 `margin-block: auto` 的内层：剩余空间为正时自动均分居中，为负时 auto 归零、内容回落顶部，不会像 `justify-content: center` + `overflow: hidden` 那样把顶部裁掉。
- 矮屏另写 `@media (max-height: 760px)` 收紧间距与装饰，不要靠缩字号救。
- 验收用 Playwright 量 `getBoundingClientRect()`，标准是**内容块中心 = 所属栏中心，误差 ≤ 2px**；至少在 1920×1080 / 1440×900 / 1366×768 / 390×844 四档量，肉眼"看着还行"不算过。
- 登录页模板复制到新项目后必须重新量：换文案长度、换主色深浅都会改变块高，别假设"同一个模板复制过去还是居中的"。
- 事故留档：心飞呼叫 1920×1080 左栏内容压在 `y=80→610`、下方空 470px；xfqx 表单固定 `height:440px` + 绝对定位，1440×900 下偏低 40px 且内容一多就溢出。

# 8. 支付技术栈锁定（心飞系列，定版后不许另选）

唯一真源：`D:\MyCode\xfjz\docs\方案设计\10-支付技术栈定版-ADR.md`。改支付先改它，再改代码。

- 渠道 SDK 只有两个：微信 **WxJava**（`wx-java-pay-spring-boot-starter` 4.8.0）、支付宝 **`alipay-sdk-java-all`**。禁止 `wechatpay-java`、`wechatpay-apache-httpclient`、`antom-sdk`、任何聚合支付 SDK
- 接入点只有一个：`xfjz-trade` 的 `/trade/inner/*`。业务项目禁止引渠道 SDK、禁止持有私钥/证书/AppSecret、禁止自写验签与回调
- 渠道编码固定 `ALI_PAY` / `WECHAT_PAY` / `MOCK` / `OFFLINE`；`ANTOM` 已停用
- 金额口径：库内与 Java 内部一律 `long` 分；跨系统 HTTP DTO 用 `BigDecimal` 元两位小数。禁止 `double`/`float`
- 支付成功只认 `tradingState=4` + `transactionId` 非空 + 金额与本地订单一致；禁止信任前端回传的「支付成功」
- 业务方回调失败必须进 `pay_notify_task` 重试（上限 6 次指数退避）；禁止在渠道回调线程里做重业务
- 业务项目下单必须带 `Idempotency-Key`；服务端按 `(app_id, product_order_no)` 唯一索引兜底
- 本地一律 MOCK 渠道联调（`pay.realEnabled=false`），不碰真实资金；沙箱仅用于验证渠道协议
- 已否决且不得重选：各项目直连渠道、Jeepay 作为底座、Antom 跨境、官方新 SDK 与 WxJava 双轨、聚合平台代收再清算
- 变更流程：改 ADR → xfjz 提交（`docs:` 前缀）→ 同步本节 → 跑 `sync-rules.ps1` 分发 → 各项目改造。只改代码不改文档 = 违规
## 技术栈版本基线（2026-11-30 现场实测，禁止凭记忆改）

所有版本均逐台取证。改版本必须走：改 pom → 打包 → 解压 fat jar 验 `BOOT-INF/lib` 内真实版本 → 改本节。

| 组件 | 定版 | 取证方式 |
| --- | --- | --- |
| JDK | 25.0.5.1 LTS | `java -version` |
| Spring Boot | 4.0.10 | pom parent + jar 内 `spring-boot-4.0.10.jar` |
| Spring Boot Admin | 4.0.4 | jar；第一位跟随 Boot 小版本，Boot 4.0 只能用 4.0.x |
| Spring Cloud | 2025.1.5（解析 5.0.5 / openfeign 5.0.4） | BOM + jar |
| Spring Cloud Alibaba | 2025.1.0.0 | BOM + jar |
| Nacos 服务端 | 3.3.1 | `:8080/v3/console/server/state` 返回 `"version":"3.3.1"` |
| Nacos 客户端 | 3.3.1（pom 显式钉版，覆盖 SCA BOM 默认的 3.1.1） | jar 内 `nacos-client-3.3.1.jar` |
| MyBatis-Plus | 3.5.18.1 | jar |
| MySQL | 8.4.13 | `select version()` |
| MySQL 驱动 | mysql-connector-j 26.10.0 | jar |
| Redis | 8.10.3 | `INFO server` |
| RabbitMQ | 4.4.1 / Erlang 29.1.3 | 15672 `/api/overview` |
| Elasticsearch | 9.5.7（服务端与客户端同版） | `:9200` + jar |
| xxl-job | 3.5.0（core 与 admin 同版；官方无 3.7.3，中央 latest=3.5.0） | jar + admin 页面 `admin_version` |
| ShardingSphere | 5.5.3 | 本地仓库 |
| Seata | 2.6.0 | 仓库 + `8091` 可连 |
| Seata Namingserver | 2.7.0（官方镜像只发 latest，digest 固定） | 7091 Console + TC 注册 healthy |
| MongoDB | 8.2.12 | 27017 |
| Kafka | 4.4.0（KRaft，无 ZK） | 9092 |
| RocketMQ | 5.5.0（broker+namesrv 同版） | 9876/10911 + Dashboard 8088 |
| Kibana | 9.5.7（必须与 ES 同版） | 5601 |
| Neo4j | 2026.10.2 | 7474/7687 |
| Qdrant | v1.20.0 | 6333/6334 |
| InfluxDB | 3.12.1-core | 8181 |
| EMQX | 6.3.0 | 1883/8883/18083 |
| Zookeeper | 3.9.3（仅 RocketMQ 老组件依赖，不用来选主） | 2181 |
| 对象存储 | RustFS / MinIO `RELEASE.2026-06-06T02-44-06Z` | 9000/9001 |
| Redisson | 4.8.0 | jar |
| Sa-Token | 1.46.0（starter 与插件统一，禁止残留 1.45.0） | 本地仓库 |
| Knife4j | 4.5.0 | jar |
| 微信 SDK | WxJava `weixin-java-pay` 4.8.0 | jar |
| 支付宝 SDK | `alipay-sdk-java` 4.40.1097.ALL（xfwm 已由 4.40.1044 对齐） | jar |

- Maven 3.9.16；本地仓库 `D:\devops\repository`；dev/test 共用 `192.168.20.88` 一套中间件
- 禁止：把 Spring Boot 升到 4.1.x/4.2.0（中央已有但定版 4.0.10）、把 nacos-client 退回 3.1.1、把 xxl-job 换成不存在的 3.7.3
- 唯一口径：**容器镜像 tag 一律以 `D:\MyCode\.compose-88.yml` 为准**（88 运行态真源，2026-11-30 实测全项无 latest）；各仓库 compose 与之不一致时改仓库，不改 88
- 禁止：把 Spring Boot Admin 填成 4.1.x（要 Boot 4.1，4.0.10 下启动报 `NoClassDefFoundError: InetAddressFilter`）；也不存在 `4.0.10` 这个 SBA 版本，Boot 4.0 只用 4.0.4
