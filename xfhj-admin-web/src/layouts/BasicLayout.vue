<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  BellOutlined,
  DownOutlined,
  LogoutOutlined,
  MenuUnfoldOutlined,
  SearchOutlined,
  SettingOutlined,
  SwapOutlined
} from '@ant-design/icons-vue'
import { findGroupByPath, menuTree, type MenuGroup } from '@/consts/menu'
import { brandAsset } from '@/consts/brand'
import { clearToken, exitTenantScope, getUser, isTenantScope } from '@/utils/auth'
import { logout } from '@/apis/auth'
import { getNotifyUnreadCount } from '@/apis/notify'
import { getCurrentTenant, type PlatformTenant } from '@/apis/platform'
import { ensurePermissions, hasMenuPermission, resetPermissions } from '@/utils/permission'
import { navPrefs, saveNavPrefs } from '@/composables/useNavPrefs'
import { dashboardHero } from '@/composables/useDashboardHero'
import SideNav from '@/components/SideNav.vue'
import NavDrawer from '@/components/NavDrawer.vue'
import NavSettings from '@/components/NavSettings.vue'
import CommandPalette from '@/components/CommandPalette.vue'

const route = useRoute()
const router = useRouter()

/** 手机（≤900）侧栏放不下，改用抽屉；其余宽度一律常驻左侧栏 */
const isMobile = ref(window.innerWidth <= 900)
const drawerOpen = ref(false)
const settingsOpen = ref(false)
const tenantInfo = ref<PlatformTenant | null>(null)
const scoped = ref(isTenantScope())
const avatarDefault = brandAsset('avatar-default.png')

/**
 * 导航收敛：平台入口只对平台根身份可见；其余分组/页面按后端已授权菜单编码过滤。
 * 后端接口未就绪（menuReady=false）时 hasMenuPermission 一律放行，避免抖动把菜单清空。
 */
const visibleGroups = computed(() =>
  menuTree
    .filter((group: MenuGroup) => !group.platformOnly || tenantInfo.value?.platform === true)
    .filter((group: MenuGroup) => hasMenuPermission(group.perm))
    .map((group: MenuGroup) => ({
      ...group,
      items: (group.items ?? []).filter((leaf) => hasMenuPermission(leaf.perm))
    }))
    .filter((group: MenuGroup) => group.path || (group.items?.length ?? 0) > 0)
)

const pageTitle = computed(() => (route.meta.title as string) || '')
const currentGroup = computed(() => findGroupByPath(route.path))
const pageGroup = computed(() => currentGroup.value?.title || '')
/** 工作台的欢迎区直接挂在顶栏，页内不再重复一张欢迎卡 */
const isDashboard = computed(() => route.path === '/dashboard')

/** 层级路径：一级分组 + 页面名；不再固定挂「工作台」，避免任何页面都被读成工作台子页 */
const crumbs = computed(() => {
  const raw: string[] = []
  if (pageGroup.value) raw.push(pageGroup.value)
  if (pageTitle.value) raw.push(pageTitle.value)
  const deduped = raw.filter((label, index) => index === 0 || label !== raw[index - 1])
  return deduped.length ? deduped : ['工作台']
})

/** 手机表头放不下完整路径，只留当前页名，避免被截成「工作台 / 线路与号码 / 线路…」 */
const headerCrumbs = computed(() => (isMobile.value ? crumbs.value.slice(-1) : crumbs.value))

function syncViewport() {
  const nextMobile = window.innerWidth <= 900
  isMobile.value = nextMobile
  if (!nextMobile) drawerOpen.value = false
}

watch(
  () => route.path,
  () => {
    drawerOpen.value = false
  }
)

const user = computed(() => getUser())

/** 命令面板的检索数据源：只放当前身份看得见的菜单，平台入口不会漏给普通租户 */
const paletteItems = computed(() =>
  visibleGroups.value.flatMap((group) => {
    if (group.path) return [{ key: group.key, title: group.title, path: group.path, group: group.title }]
    return (group.items ?? []).map((leaf) => ({ key: leaf.key, title: leaf.title, path: leaf.path, group: group.title }))
  })
)
const paletteOpen = ref(false)

/** Ctrl+K / ⌘K 打开菜单搜索；输入框里再按一次是关闭 */
function onGlobalKeydown(event: KeyboardEvent) {
  if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 'k') return
  event.preventDefault()
  paletteOpen.value = !paletteOpen.value
}
const tenantLabel = computed(() => {
  if (!tenantInfo.value) return ''
  const name = tenantInfo.value.tenantName || ''
  const code = tenantInfo.value.tenantCode || ''
  return [name, code].filter(Boolean).join(' · ')
})

async function loadTenant() {
  try {
    const res = await getCurrentTenant()
    tenantInfo.value = res.data
  } catch {
    tenantInfo.value = null
  }
}

/* 顶栏未读红点：60s 轮询，失败静默不影响主流程 */
const notifyUnread = ref(0)
let notifyTimer: number | undefined

async function loadNotifyUnread() {
  /* userId 允许为空：后端按令牌识别当前用户，演示侧由 mock 兜底到演示账号 */
  try {
    const count = await getNotifyUnreadCount(user.value?.userId)
    notifyUnread.value = Number(count) || 0
  } catch {
    // 红点取不到就当没有，不打扰用户
  }
}

function goNotify() {
  router.push('/calling/notify')
}

/* 通知页标已读/全部已读后，顶栏红点同步重取 */
function onNotifyRead() {
  loadNotifyUnread()
}

onMounted(() => {
  syncViewport()
  window.addEventListener('resize', syncViewport)
  loadNotifyUnread()
  notifyTimer = window.setInterval(loadNotifyUnread, 60000)
  window.addEventListener('xfhj:notify-read', onNotifyRead)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', syncViewport)
  window.removeEventListener('xfhj:notify-read', onNotifyRead)
})
onMounted(() => window.addEventListener('keydown', onGlobalKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onGlobalKeydown))
onMounted(loadTenant)
onMounted(() => ensurePermissions())
onMounted(() => {
  loadNotifyUnread()
  notifyTimer = window.setInterval(loadNotifyUnread, 60000)
})
onBeforeUnmount(() => {
  if (notifyTimer) window.clearInterval(notifyTimer)
})

function go(path: string) {
  drawerOpen.value = false
  router.push(path)
}

function openDrawer() {
  drawerOpen.value = true
}

function setCollapsed(value: boolean) {
  saveNavPrefs({ ...navPrefs, collapsed: value })
}

function onExitScope() {
  exitTenantScope()
  resetPermissions()
  scoped.value = false
  message.success('已退出租户作用域，恢复平台身份')
  window.location.href = '/dashboard'
}

async function onLogout() {
  try {
    const userId = user.value?.userId
    if (userId) await logout(userId)
  } catch {
    // 退出接口失败不阻塞本地清理
  } finally {
    clearToken()
    resetPermissions()
    message.success('已退出登录')
    router.push('/login')
  }
}
</script>

<template>
  <div class="layout">
    <SideNav
      v-if="!isMobile"
      :groups="visibleGroups"
      :active-path="route.path"
      :expand="navPrefs.expand"
      :collapsed="navPrefs.collapsed"
      @select="go"
      @update:collapsed="setCollapsed"
    />

    <div class="main">
      <a-layout-header class="header" :class="{ 'header--hero': isDashboard }">
        <div class="header__left">
          <button
            v-if="isMobile"
            class="header__icon-btn"
            type="button"
            aria-label="打开菜单"
            aria-haspopup="dialog"
            :aria-expanded="drawerOpen"
            @click="openDrawer"
          >
            <MenuUnfoldOutlined />
          </button>

          <p v-if="!isDashboard" class="header__crumb">
            <template v-for="(label, index) in headerCrumbs" :key="label">
              <span v-if="index > 0" class="header__sep">/</span>
              <span :class="{ 'header__crumb-current': index === headerCrumbs.length - 1 }">{{ label }}</span>
            </template>
          </p>
        </div>

        <div v-if="isDashboard" class="header__hero">
          <div class="hero">
            <div class="hero__main">
              <h1 class="hero__title">你好，{{ user?.userName || user?.loginId || '管理员' }}</h1>
              <span class="hero__desc">全域运行概览 · 租户、账号、坐席、通话与线路</span>
            </div>
            <div class="hero__actions">
              <a-button v-if="dashboardHero.onboardingDone" size="small" @click="dashboardHero.onShowOnboarding()">
                开通进度
              </a-button>
              <span class="hero__stamp">更新 {{ dashboardHero.updatedAt || '—' }}</span>
              <a-button size="small" :loading="dashboardHero.loading" @click="dashboardHero.onRefresh()">
                刷新
              </a-button>
            </div>
          </div>
        </div>

        <div class="header__right">
          <a-tooltip title="站内通知">
            <button class="header__icon-btn" type="button" aria-label="站内通知" @click="goNotify">
              <a-badge :count="notifyUnread" :overflow-count="99">
                <BellOutlined />
              </a-badge>
            </button>
          </a-tooltip>

          <a-tooltip title="搜索菜单（Ctrl K）">
            <button class="header__icon-btn" type="button" aria-label="搜索菜单" @click="paletteOpen = true">
              <SearchOutlined />
            </button>
          </a-tooltip>

          <a-tooltip v-if="tenantLabel" title="当前登录租户">
            <a-tag :color="scoped ? 'orange' : 'blue'" class="header__tenant">
              {{ tenantLabel }}
            </a-tag>
          </a-tooltip>

          <a-tooltip title="导航设置">
            <button
              class="header__icon-btn"
              type="button"
              aria-label="导航设置"
              @click="settingsOpen = true"
            >
              <SettingOutlined />
            </button>
          </a-tooltip>

          <a-dropdown>
            <button class="header__user" type="button">
              <a-avatar :size="28" :src="avatarDefault" alt="用户头像" />
              <span class="header__username">{{ user?.userName || user?.loginId || '未登录' }}</span>
              <DownOutlined class="header__arrow" />
            </button>
            <template #overlay>
              <a-menu>
                <a-menu-item key="navSettings" @click="settingsOpen = true">
                  <SettingOutlined />
                  导航设置
                </a-menu-item>
                <a-menu-item v-if="scoped" key="exitScope" @click="onExitScope">
                  <SwapOutlined />
                  退出租户作用域
                </a-menu-item>
                <a-menu-item key="logout" @click="onLogout">
                  <LogoutOutlined />
                  退出登录
                </a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
        </div>
      </a-layout-header>

      <a-layout-content class="content">
        <div class="content__inner">
          <RouterView />
        </div>
      </a-layout-content>
    </div>

    <NavDrawer
      :open="drawerOpen"
      :groups="visibleGroups"
      :active-path="route.path"
      :expand="navPrefs.expand"
      @close="drawerOpen = false"
      @select="go"
    />
    <NavSettings :open="settingsOpen" @close="settingsOpen = false" />
    <CommandPalette v-model:open="paletteOpen" :items="paletteItems" @select="go" />
  </div>
</template>

<style scoped lang="less">
.layout {
  display: flex;
  width: 100%;
  max-width: 100vw;
  height: 100vh;
  overflow: hidden;
  background: var(--xf-bg);
}

.main {
  display: flex;
  flex-direction: column;
  flex: 1 1 0;
  width: 0;
  min-width: 0;
  max-width: 100%;
  height: 100vh;
  overflow: hidden;
}

.header {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  min-width: 0;
  gap: var(--xf-gap);
  height: 64px;
  flex: none;
  /* 左右 16 与内容区卡片对齐，面包屑/欢迎区不再比卡片多缩进 8px */
  padding: 0 var(--xf-gap-md);
  background: var(--xf-surface);

  /* 下边线用伪元素画，表头内容才是精确的 64px 居中 */
  &::after {
    content: '';
    position: absolute;
    right: 0;
    bottom: 0;
    left: 0;
    height: 1px;
    background: var(--xf-border);
  }
}

.header__left {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

/* 工作台欢迎区进顶栏：顶栏按内容自适应高度，欢迎区在剩余空间里居中 */
.header--hero {
  height: auto;
  min-height: 56px;
  padding-block: 0;
  align-items: center;
}

/* 工作台不显示面包屑，空的左槽位不再吃掉一个 12px 间距 */
.header--hero .header__left {
  display: none;
}

.header__hero {
  display: flex;
  flex: 1 1 auto;
  align-items: center;
  justify-content: flex-start;
  min-width: 0;
}

.hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  min-width: 0;
  gap: var(--xf-gap);
}

.hero__main {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.hero__title {
  flex: none;
  font-size: var(--xf-font-md);
  line-height: 22px;
}

.hero__desc {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.hero__actions {
  display: flex;
  align-items: center;
  flex: none;
  gap: var(--xf-gap-xs);
}

.hero__stamp {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  font-variant-numeric: tabular-nums;
}

.header__crumb {
  margin: 0;
  font-size: var(--xf-font-xs);
  line-height: 18px;
  color: var(--xf-text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.header__sep {
  margin: 0 var(--xf-gap-xs);
}

.header__crumb-current {
  color: var(--xf-text-2);
}

.header__right {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  flex: none;
}

.header__icon-btn {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  flex: none;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-2);
  font-size: var(--xf-font-md);
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;

  &:hover {
    background: var(--xf-bg);
    color: var(--xf-primary);
  }

  &:active {
    background: var(--xf-primary-tint);
  }
}

.header__tenant {
  margin-inline-end: 0;
  font-variant-numeric: tabular-nums;
}

.header__user {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  height: 36px;
  padding: 0 var(--xf-gap-xs);
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  line-height: 1;
  cursor: pointer;
  transition: background-color 0.15s ease;

  &:hover {
    background: var(--xf-bg);
  }

  &:active {
    background: var(--xf-primary-tint);
  }
}

.header__username {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.header__arrow {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.content {
  flex: 1 1 0;
  width: 100%;
  max-width: 100%;
  min-width: 0;
  min-height: 0;
  /* 内容区四周 16px：24px 会让侧栏、卡片、表格之间显得松散 */
  padding: var(--xf-gap-md);
  overflow-x: hidden;
  overflow-y: auto;
  background: var(--xf-bg);
}

/* 内容区铺满侧栏之外的全部宽度；超宽屏不再固定 1600px 居中，避免右侧出现整块空白 */
.content__inner {
  width: 100%;
  max-width: 100%;
  min-width: 0;
}

/* 页面位置只由表头面包屑承担，页内不再重复一层大标题 */

@media (max-width: 900px) {
  .header {
    height: 56px;
    padding: 0 var(--xf-gap);
  }

  .header--hero {
    height: auto;
    min-height: 56px;
    padding-block: var(--xf-gap-hair);
  }

  /* 手机上工作台仍需要抽屉入口，左槽位保留 */
  .header--hero .header__left {
    display: flex;
  }

  .hero__desc,
  .hero__stamp {
    display: none;
  }

  .header__username,
  .header__arrow {
    display: none;
  }

  .header__tenant {
    max-width: 138px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .content {
    padding: var(--xf-gap);
  }
}

@media (max-width: 420px) {
  .header__tenant {
    display: none;
  }
}
</style>
