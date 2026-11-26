<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  DownOutlined,
  LogoutOutlined,
  MenuUnfoldOutlined,
  SettingOutlined,
  SwapOutlined
} from '@ant-design/icons-vue'
import { findGroupByPath, menuTree, type MenuGroup } from '@/consts/menu'
import { brandAsset } from '@/consts/brand'
import { clearToken, exitTenantScope, getUser, isTenantScope } from '@/utils/auth'
import { logout } from '@/apis/auth'
import { getCurrentTenant, type PlatformTenant } from '@/apis/platform'
import { ensurePermissions, resetPermissions } from '@/utils/permission'
import { navPrefs, saveNavPrefs } from '@/composables/useNavPrefs'
import SideNav from '@/components/SideNav.vue'
import NavDrawer from '@/components/NavDrawer.vue'
import NavSettings from '@/components/NavSettings.vue'

const route = useRoute()
const router = useRouter()

/** 手机（≤900）侧栏放不下，改用抽屉；其余宽度一律常驻左侧栏 */
const isMobile = ref(window.innerWidth <= 900)
const drawerOpen = ref(false)
const settingsOpen = ref(false)
const tenantInfo = ref<PlatformTenant | null>(null)
const scoped = ref(isTenantScope())
const avatarDefault = brandAsset('avatar-default.png')

/** 平台运营入口只对平台根身份可见，普通租户与作用域令牌都看不到 */
const visibleGroups = computed(() =>
  menuTree.filter((group: MenuGroup) => !group.platformOnly || tenantInfo.value?.platform === true)
)

const pageTitle = computed(() => (route.meta.title as string) || '')
const currentGroup = computed(() => findGroupByPath(route.path))
const pageGroup = computed(() => currentGroup.value?.title || '')
const showPageHead = computed(
  () => !!pageTitle.value && !route.meta.selfHeader && route.path !== '/dashboard'
)

/** 层级路径；相邻同名的段去掉，避免 /dashboard 出现「工作台/工作台/工作台」 */
const crumbs = computed(() => {
  const raw: string[] = ['工作台']
  if (pageGroup.value) raw.push(pageGroup.value)
  if (pageTitle.value) raw.push(pageTitle.value)
  return raw.filter((label, index) => index === 0 || label !== raw[index - 1])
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
const tenantLabel = computed(() => {
  if (!tenantInfo.value) return ''
  return `${tenantInfo.value.tenantName} · ${tenantInfo.value.tenantCode}`
})

async function loadTenant() {
  try {
    const res = await getCurrentTenant()
    tenantInfo.value = res.data
  } catch {
    tenantInfo.value = null
  }
}

onMounted(() => {
  syncViewport()
  window.addEventListener('resize', syncViewport)
})
onBeforeUnmount(() => window.removeEventListener('resize', syncViewport))
onMounted(loadTenant)
onMounted(() => ensurePermissions())

function go(path: string) {
  drawerOpen.value = false
  router.push(path)
}

function openDrawer() {
  drawerOpen.value = true
}

function setCollapsed(value: boolean) {
  saveNavPrefs({ ...navPrefs, collapsed: value, favorites: [...navPrefs.favorites] })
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
      :favorites="navPrefs.favorites"
      :expand="navPrefs.expand"
      :collapsed="navPrefs.collapsed"
      @select="go"
      @update:collapsed="setCollapsed"
    />

    <div class="main">
      <a-layout-header class="header">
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

          <p class="header__crumb">
            <template v-for="(label, index) in headerCrumbs" :key="label">
              <span v-if="index > 0" class="header__sep">/</span>
              <span :class="{ 'header__crumb-current': index === headerCrumbs.length - 1 }">{{ label }}</span>
            </template>
          </p>
        </div>

        <div class="header__right">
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
          <header v-if="showPageHead" class="page-head">
            <h1 class="page-head__title">{{ pageTitle }}</h1>
          </header>
          <RouterView />
        </div>
      </a-layout-content>
    </div>

    <NavDrawer
      :open="drawerOpen"
      :groups="visibleGroups"
      :active-path="route.path"
      :favorites="navPrefs.favorites"
      :expand="navPrefs.expand"
      @close="drawerOpen = false"
      @select="go"
    />
    <NavSettings :open="settingsOpen" @close="settingsOpen = false" />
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
  /* 左内边距与内容区对齐（原来 20 会让面包屑比页面标题左移 4px） */
  padding: 0 var(--xf-gap-lg);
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
  padding: var(--xf-gap-lg);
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

/* 页头只保留标题，位置提示统一由表头面包屑承担 */
.page-head {
  margin-bottom: var(--xf-gap);

  &__title {
    margin: 0;
    font-size: var(--xf-font-lg);
    font-weight: 600;
    line-height: 28px;
    /* 大字略收紧字距，20px 标题才不散 */
    letter-spacing: -0.01em;
    color: var(--xf-text-1);
  }
}

@media (max-width: 900px) {
  .header {
    height: 56px;
    padding: 0 var(--xf-gap);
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
