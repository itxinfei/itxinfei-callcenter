# 后台前端改动须知

改这个目录里的任何界面之前，先读仓库根的 `DESIGN.md` 第 11 节（后台体验约定 · 冻结）与 `docs/21-后台体验优化计划.md`。以下几条是用户已拍板的，不要改回去：

- 工作台欢迎区由顶栏（`layouts/BasicLayout.vue`）渲染，`views/dashboard/index.vue` 只通过 `useDashboardHero` 同步状态，不要在页内再加一份。
- 内容区 padding 16、顶栏左右 16、卡片内边距 16、区块间距 12，不要回退成 24。
- 侧栏字号 15，保留「收起侧栏」，不加回「常用」，不做顶部 mega-menu。
- 页内不放重复一级大标题，靠面包屑最后一段定位。
- 状态色只从 `src/consts/status.ts` 取，页面不再自写 `STATUS_COLOR`；「停用/离线/已结束」用灰，红只给故障与危险动作。
- 术语：坐席（值显示工号）、分机、线路（首次写「线路（中继）」）、号码、技能组队列。
- 列表统一 `size="small"`；操作列固定右侧，直出最多 2 个，其余进「更多」；删除单独靠右。
- Toast 写「动词 + 对象 + 结果」，不写「已删除」「已保存」这种没有信息量的句子。

提交前跑：

```bash
npx vue-tsc --noEmit
npm run lint:ui
npm run build
```
