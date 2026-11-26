import { reactive } from 'vue'

/**
 * 工作台欢迎区的跨组件状态：欢迎区渲染在全局顶栏，
 * 刷新与更新时间仍由工作台页面掌握，避免把数据请求复制到布局层。
 */
export const dashboardHero = reactive({
  updatedAt: '',
  loading: false,
  onRefresh: () => {}
})

export function resetDashboardHero() {
  dashboardHero.updatedAt = ''
  dashboardHero.loading = false
  dashboardHero.onRefresh = () => {}
}
