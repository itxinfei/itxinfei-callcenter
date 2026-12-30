import { createRouter, createWebHashHistory, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { getToken } from '@/utils/auth'
import { ensurePermissions, hasMenuPermission, isMenuReady } from '@/utils/permission'
import { findGroupByPath, findLeafByPath } from '@/consts/menu'
import { getCurrentTenant } from '@/apis/platform'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/',
    component: () => import('@/layouts/BasicLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '工作台' }
      },
      {
        path: 'platform/tenant',
        name: 'platform-tenant',
        component: () => import('@/views/platform/tenant/index.vue'),
        meta: { title: '租户后台' }
      },
      {
        path: 'calling/seat',
        name: 'calling-seat',
        component: () => import('@/views/calling/seat/index.vue'),
        meta: { title: '坐席管理' }
      },
      {
        path: 'calling/workbench',
        name: 'calling-workbench',
        component: () => import('@/views/calling/workbench/index.vue'),
        meta: { title: '坐席工作台' }
      },
      {
        path: 'calling/skill',
        name: 'calling-skill',
        component: () => import('@/views/calling/skill/index.vue'),
        meta: { title: '技能组' }
      },
      {
        path: 'calling/trunk',
        name: 'calling-trunk',
        component: () => import('@/views/calling/trunk/index.vue'),
        meta: { title: '线路管理' }
      },
      {
        path: 'calling/line-provider',
        name: 'calling-line-provider',
        component: () => import('@/views/calling/line-provider/index.vue'),
        meta: { title: '线路供应商' }
      },
      {
        path: 'calling/number',
        name: 'calling-number',
        component: () => import('@/views/calling/number/index.vue'),
        meta: { title: '号码管理' }
      },
      {
        path: 'calling/did',
        name: 'calling-did',
        component: () => import('@/views/calling/did/index.vue'),
        meta: { title: 'DID 归属' }
      },
      {
        path: 'calling/voice',
        name: 'calling-voice',
        component: () => import('@/views/calling/voice/index.vue'),
        meta: { title: '语音文件' }
      },
      {
        path: 'calling/schedule',
        name: 'calling-schedule',
        component: () => import('@/views/calling/schedule/index.vue'),
        meta: { title: '日程管理' }
      },
      {
        path: 'calling/seat-schedule',
        name: 'calling-seat-schedule',
        component: () => import('@/views/calling/seat-schedule/index.vue'),
        meta: { title: '坐席排班' }
      },
      {
        path: 'calling/route',
        name: 'calling-route',
        component: () => import('@/views/calling/route/index.vue'),
        meta: { title: '路由管理' }
      },
      {
        path: 'calling/cdr',
        name: 'calling-cdr',
        component: () => import('@/views/calling/cdr/index.vue'),
        meta: { title: '通话记录' }
      },
      {
        path: 'calling/monitor',
        name: 'calling-monitor',
        component: () => import('@/views/calling/monitor/index.vue'),
        meta: { title: '实时监控' }
      },
      {
        path: 'calling/monitor-wallboard',
        name: 'calling-monitor-wallboard',
        component: () => import('@/views/calling/monitor/wallboard.vue'),
        meta: { title: '实时大屏' }
      },
      {
        path: 'calling/outbound',
        name: 'calling-outbound',
        component: () => import('@/views/calling/outbound/index.vue'),
        meta: { title: '外呼任务' }
      },
      {
        path: 'calling/dnc',
        name: 'calling-dnc',
        component: () => import('@/views/calling/dnc/index.vue'),
        meta: { title: '禁呼名单' }
      },
      {
        path: 'calling/dnc-override',
        name: 'calling-dnc-override',
        component: () => import('@/views/calling/dnc-override/index.vue'),
        meta: { title: '人工覆盖' }
      },
      {
        path: 'calling/quiet-period',
        name: 'calling-quiet-period',
        component: () => import('@/views/calling/quiet-period/index.vue'),
        meta: { title: '禁呼时段' }
      },
      {
        path: 'calling/intercept-log',
        name: 'calling-intercept-log',
        component: () => import('@/views/calling/intercept-log/index.vue'),
        meta: { title: '拦截记录' }
      },
      {
        path: 'calling/report',
        name: 'calling-report',
        component: () => import('@/views/calling/report/index.vue'),
        meta: { title: '通话报表' }
      },
      {
        path: 'calling/sla',
        name: 'calling-sla',
        component: () => import('@/views/calling/sla/index.vue'),
        meta: { title: '服务水平报表' }
      },
      {
        path: 'calling/worktime',
        name: 'calling-worktime',
        component: () => import('@/views/calling/worktime/index.vue'),
        meta: { title: '坐席工时' }
      },
      {
        path: 'calling/summary',
        name: 'calling-summary',
        component: () => import('@/views/calling/summary/index.vue'),
        meta: { title: '通话摘要' }
      },
      {
        path: 'calling/billing-rate',
        name: 'calling-billing-rate',
        component: () => import('@/views/calling/billing-rate/index.vue'),
        meta: { title: '费率配置' }
      },
      {
        path: 'calling/billing-budget',
        name: 'calling-billing-budget',
        component: () => import('@/views/calling/billing-budget/index.vue'),
        meta: { title: '月度预算' }
      },
      {
        path: 'calling/quality',
        name: 'calling-quality',
        component: () => import('@/views/calling/quality/index.vue'),
        meta: { title: '录音质检' }
      },
      {
        path: 'calling/quality-sample',
        name: 'calling-quality-sample',
        component: () => import('@/views/calling/quality-sample/index.vue'),
        meta: { title: '质检抽检' }
      },
      {
        path: 'calling/eval',
        name: 'calling-eval',
        component: () => import('@/views/calling/eval/index.vue'),
        meta: { title: '服务评价' }
      },
      {
        path: 'calling/ticket',
        name: 'calling-ticket',
        component: () => import('@/views/calling/ticket/index.vue'),
        meta: { title: '工单' }
      },
      {
        path: 'calling/notify',
        name: 'calling-notify',
        component: () => import('@/views/calling/notify/index.vue'),
        meta: { title: '站内通知' }
      },
      {
        path: 'calling/customer',
        name: 'calling-customer',
        component: () => import('@/views/calling/customer/index.vue'),
        meta: { title: '客户档案' }
      },
      {
        path: 'ivr/agent',
        name: 'ivr-agent',
        component: () => import('@/views/ivr/agent/index.vue'),
        meta: { title: '智能体管理' }
      },
      {
        path: 'ivr/flow',
        name: 'ivr-flow',
        component: () => import('@/views/ivr/flow/index.vue'),
        meta: { title: '流程管理' }
      },
      {
        path: 'ivr/skill',
        name: 'ivr-skill',
        component: () => import('@/views/ivr/skill/index.vue'),
        meta: { title: '智能体技能' }
      },
      {
        path: 'ivr/model',
        name: 'ivr-model',
        component: () => import('@/views/ivr/model/index.vue'),
        meta: { title: '模型配置' }
      },
      {
        path: 'ivr/knowledge',
        name: 'ivr-knowledge',
        component: () => import('@/views/ivr/knowledge/index.vue'),
        meta: { title: '知识库' }
      },
      {
        path: 'ivr/variable',
        name: 'ivr-variable',
        component: () => import('@/views/ivr/variable/index.vue'),
        meta: { title: '智能体变量' }
      },
      {
        path: 'ivr/profile',
        name: 'ivr-profile',
        component: () => import('@/views/ivr/profile/index.vue'),
        meta: { title: '用户画像' }
      },
      {
        path: 'ivr/prompt',
        name: 'ivr-prompt',
        component: () => import('@/views/ivr/prompt/index.vue'),
        meta: { title: 'AI 提示词' }
      },
      {
        path: 'system/user',
        name: 'system-user',
        component: () => import('@/views/system/user/index.vue'),
        meta: { title: '用户管理' }
      },
      {
        path: 'system/role',
        name: 'system-role',
        component: () => import('@/views/system/role/index.vue'),
        meta: { title: '角色管理' }
      },
      {
        path: 'system/menu',
        name: 'system-menu',
        component: () => import('@/views/system/menu/index.vue'),
        meta: { title: '菜单权限' }
      },
      {
        path: 'system/org',
        name: 'system-org',
        component: () => import('@/views/system/org/index.vue'),
        meta: { title: '组织机构' }
      },
      {
        path: 'system/dict',
        name: 'system-dict',
        component: () => import('@/views/system/dict/index.vue'),
        meta: { title: '字典管理' }
      },
      {
        path: 'system/param',
        name: 'system-param',
        component: () => import('@/views/system/param/index.vue'),
        meta: { title: '系统参数' }
      },
      {
        path: 'system/log',
        name: 'system-log',
        component: () => import('@/views/system/log/index.vue'),
        meta: { title: '操作日志' }
      },
      {
        path: 'system/webhook',
        name: 'system-webhook',
        component: () => import('@/views/system/webhook/index.vue'),
        meta: { title: '事件订阅' }
      },
      {
        path: 'system/monitor-setting',
        name: 'system-monitor-setting',
        component: () => import('@/views/system/monitor-setting/index.vue'),
        meta: { title: '监控设置' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/error/404.vue'),
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  // 静态托管（GitHub Pages 一类没有 SPA fallback 的站点）走 hash 路由：
  // history 模式深链刷新会 404；hash 路由刷新永远落在 index.html。
  // 开关由构建期环境变量 VITE_HASH_ROUTER 决定，与业务无关
  history: import.meta.env.VITE_HASH_ROUTER === 'true'
    ? createWebHashHistory(import.meta.env.BASE_URL)
    : createWebHistory(import.meta.env.BASE_URL),
  routes
})

/**
 * URL 级门禁：菜单树里没有 perm 的页面视为公开，直接放行（其操作仍受按钮/接口权限约束）。
 * - 平台入口：要求后端 /tenant/current 返回 platform=true，拒绝时落 404；
 * - 普通页面：菜单权限已加载且当前用户未被授权该页编码时，落 404。
 * 接口未就绪（菜单权限请求失败）时不拦截，避免网络抖动把用户锁在门外；
 * 真正的边界仍在后端 @Function 与 URL 权限，这里是纵深防御。
 */
router.beforeEach(async (to) => {
  if (to.path === '/login') return true
  if (!getToken()) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  await ensurePermissions()
  const group = findGroupByPath(to.path)
  const leaf = findLeafByPath(to.path)
  if (group?.platformOnly) {
    const allowed = await getCurrentTenant()
      .then((res) => res.data?.platform === true)
      .catch(() => false)
    return allowed ? true : { path: '/404' }
  }
  const perm = leaf?.perm ?? group?.perm
  if (perm && isMenuReady() && !hasMenuPermission(perm)) {
    return { path: '/404' }
  }
  return true
})

export default router
