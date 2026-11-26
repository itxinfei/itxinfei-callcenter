<script setup lang="ts">
import { computed, h, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  DownOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  SwapOutlined
} from '@ant-design/icons-vue'
import { menuTree, type MenuItem } from '@/consts/menu'
import { brandAsset, moduleIcon } from '@/consts/brand'
import { clearToken, exitTenantScope, getUser, isTenantScope } from '@/utils/auth'
import { logout } from '@/apis/auth'
import { getCurrentTenant, type PlatformTenant } from '@/apis/platform'
import { ensurePermissions, resetPermissions } from '@/utils/permission'

const route = useRoute()
const router = useRouter()
/** 桌面端默认收起，点击汉堡按钮才滑出抽屉；移动端用 mobileMenuOpen */
const collapsed = ref(true)
const isMobile = ref(window.innerWidth <= 900)
const mobileMenuOpen = ref(false)
const tenantInfo = ref<PlatformTenant | null>(null)
const scoped = ref(isTenantScope())
const logoMark = brandAsset('logo-mark-white.png')
const avatarDefault = brandAsset('avatar-default.png')

const siderCollapsed = computed(() => (isMobile.value ? !mobileMenuOpen.value : collapsed.value))
const showBrandText = computed(() => (isMobile.value ? mobileMenuOpen.value : !collapsed.value))
/** 抽屉当前是否可见：移动端点开，桌面端未收起 */
const siderOpen = computed(() => (isMobile.value ? mobileMenuOpen.value : !collapsed.value))
/** 当前页标题与所属分组，用于内容区统一页头 */
const pageTitle = computed(() => (route.meta.title as string) || '')
const pageGroup = computed(() => {
  const hit = menuTree.find((item: MenuItem) => item.children?.some((c) => c.path === route.path))
  return hit?.title || ''
})

function syncViewport() {
  const next = window.innerWidth <= 900
  if (next === isMobile.value) return
  isMobile.value = next
  mobileMenuOpen.value = false
}

watch(mobileMenuOpen, (open) => {
  document.body.style.overflow = open ? 'hidden' : ''
})

watch(
  () => route.path,
  () => {
    mobileMenuOpen.value = false
  }
)

const icons: Record<string, string> = {
  dashboard: moduleIcon('dashboard'),
  calling: moduleIcon('seat'),
  platform: moduleIcon('tenant'),
  ivr: moduleIcon('agent'),
  system: moduleIcon('settings')
}

const selectedKeys = computed(() => [route.path])

/** 平台运营菜单只对平台根身份可见；作用域令牌与普通租户账号都看不到 */
const visibleMenu = computed(() =>
  menuTree.filter((item: MenuItem) => item.key !== 'platform' || tenantInfo.value?.platform === true)
)

/** 静态菜单转 ant-design-vue 的 items 结构 */
const menuItems = computed(() =>
  visibleMenu.value.map((item: MenuItem) => {
    const iconSrc = icons[item.key]
    return {
      key: item.path || item.key,
      label: item.title,
      icon: iconSrc
        ? () => h('img', { src: iconSrc, class: 'menu-icon', alt: '', 'aria-hidden': 'true' })
        : undefined,
      children: item.children?.map((child) => ({
        key: child.path || child.key,
        label: child.title
      }))
    }
  })
)

const DEFAULT_OPEN_KEYS = ['calling', 'platform', 'ivr', 'system']
const openKeys = ref<string[]>(isMobile.value ? [] : [...DEFAULT_OPEN_KEYS])
watch(siderCollapsed, (collapsedNow) => {
  // 收起时清空展开项，避免 Ant 把展开的子菜单渲染成悬浮层
  if (collapsedNow) {
    openKeys.value = []
    return
  }
  // 抽屉打开后恢复默认展开的分组（桌面与移动一致）
  setTimeout(() => {
    openKeys.value = [...DEFAULT_OPEN_KEYS]
  }, 0)
})
watch(isMobile, (mobile) => {
  if (!mobile) openKeys.value = [...DEFAULT_OPEN_KEYS]
})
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
onBeforeUnmount(() => {
  window.removeEventListener('resize', syncViewport)
  document.body.style.overflow = ''
})
onMounted(loadTenant)
onMounted(() => ensurePermissions())

function toggleSider() {
  if (isMobile.value) {
    mobileMenuOpen.value = !mobileMenuOpen.value
  } else {
    collapsed.value = !collapsed.value
  }
}

function closeSider() {
  mobileMenuOpen.value = false
  collapsed.value = true
}

function onMenuClick({ key }: { key: string | number }) {
  mobileMenuOpen.value = false
  // 桌面端选中菜单后自动收起抽屉，避免菜单常驻挡内容
  if (!isMobile.value) collapsed.value = true
  router.push(String(key))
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
  <a-layout class="layout">
    <aside class="layout__sider" :class="{ 'is-open': siderOpen }">
      <div class="brand">
        <div class="brand__mark">
          <img :src="logoMark" alt="心飞呼叫" />
        </div>
        <span v-if="showBrandText" class="brand__name">心飞呼叫</span>
      </div>
      <a-menu
        v-if="siderOpen"
        v-model:openKeys="openKeys"
        :selected-keys="selectedKeys"
        mode="inline"
        :items="menuItems"
        class="layout__menu"
        @click="onMenuClick"
      />
    </aside>

    <div v-if="siderOpen" class="layout__mask" @click="closeSider" />

    <a-layout>
      <a-layout-header class="header">
        <button
          class="header__collapse"
          type="button"
          :aria-label="siderCollapsed ? '展开菜单' : '收起菜单'"
          @click="toggleSider"
        >
          <MenuUnfoldOutlined v-if="siderCollapsed" />
          <MenuFoldOutlined v-else />
        </button>

        <div class="header__right">
          <a-tooltip v-if="tenantLabel" title="当前登录租户">
            <a-tag :color="scoped ? 'orange' : 'blue'" class="header__tenant">
              {{ tenantLabel }}
            </a-tag>
          </a-tooltip>
          <a-dropdown>
            <button class="header__user" type="button">
              <a-avatar :size="28" :src="avatarDefault" alt="用户头像" />
              <span class="header__username">{{ user?.userName || user?.loginId || '未登录' }}</span>
              <DownOutlined class="header__arrow" />
            </button>
            <template #overlay>
              <a-menu>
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
          <header v-if="pageTitle && !route.meta.selfHeader && route.path !== '/dashboard'" class="page-head">
            <h1 class="page-head__title">{{ pageTitle }}</h1>
            <p class="page-head__crumb">
              <span>工作台</span>
              <template v-if="pageGroup">
                <span class="page-head__sep">/</span>
                <span>{{ pageGroup }}</span>
              </template>
              <span class="page-head__sep">/</span>
              <span class="page-head__current">{{ pageTitle }}</span>
            </p>
          </header>
          <RouterView />
        </div>
      </a-layout-content>
    </a-layout>
  </a-layout>
</template>

<style scoped lang="less">
.layout {
  height: 100vh;
}

/* 侧栏改为抽屉：默认不占位，点汉堡才滑出，内容区始终满宽 */
.layout__sider {
  position: fixed;
  inset: 0 auto 0 0;
  width: 220px;
  z-index: 1001;
  overflow-x: hidden;
  overflow-y: auto;
  background: var(--xf-surface);
  border-right: 1px solid var(--xf-border);
  box-shadow: var(--xf-shadow);
  visibility: hidden;
  pointer-events: none;
  transform: translateX(-100%);
  transition: transform 0.2s ease, visibility 0.2s ease;
}

.layout__sider.is-open {
  visibility: visible;
  pointer-events: auto;
  transform: translateX(0);
}

.layout__mask {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: var(--xf-mask);
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 64px;
  padding: 0 18px;
  overflow: hidden;
  white-space: nowrap;

  &__mark {
    display: grid;
    place-items: center;
    width: 28px;
    height: 28px;
    flex: 0 0 28px;
    border-radius: 8px;
    background: var(--xf-primary);
    box-shadow: var(--xf-shadow);

    img {
      width: 22px;
      height: 22px;
      object-fit: contain;
    }
  }

  &__name {
    font-size: 16px;
    font-weight: 600;
    letter-spacing: 0.5px;
    color: var(--xf-text-1);
  }
}

.layout__menu {
  max-height: calc(100vh - 64px);
  overflow-y: auto;
  background: transparent;
  border-inline-end: 0;

  :deep(.menu-icon) {
    width: 18px;
    height: 18px;
    object-fit: contain;
    vertical-align: middle;
  }
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 64px;
  padding: 0 20px;
  background: var(--xf-surface);
  border-bottom: 1px solid var(--xf-border);

  &__collapse {
    display: grid;
    place-items: center;
    width: 32px;
    height: 32px;
    border: none;
    border-radius: var(--xf-radius-sm);
    background: transparent;
    color: var(--xf-text-2);
    font-size: 18px;
    cursor: pointer;

    &:hover {
      background: var(--xf-bg);
      color: var(--xf-primary);
    }
  }

  &__right {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  &__tenant {
    margin-inline-end: 0;
    font-variant-numeric: tabular-nums;
  }

  &__user {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 4px 8px;
    border: none;
    border-radius: 8px;
    background: transparent;
    cursor: pointer;

    &:hover {
      background: var(--xf-bg);
    }
  }

  &__username {
    font-size: 13px;
    color: var(--xf-text-2);
  }

  &__arrow {
    font-size: 11px;
    color: var(--xf-text-3);
  }
}

.content {
  padding: var(--xf-gap-lg);
  overflow-y: auto;
  background: var(--xf-bg);
}

.content__inner {
  max-width: 1600px;
  margin: 0 auto;
}

/* 内容区统一页头：标题 + 面包屑，避免二级页一进来只有一行筛选 */
.page-head {
  margin-bottom: var(--xf-gap);
  padding: 0 2px;

  &__title {
    margin: 0;
    font-size: 20px;
    font-weight: 600;
    line-height: 28px;
    color: var(--xf-text-1);
  }

  &__crumb {
    margin: 4px 0 0;
    font-size: 12px;
    line-height: 18px;
    color: var(--xf-text-3);
  }

  &__sep {
    margin: 0 6px;
  }

  &__current {
    color: var(--xf-text-2);
  }
}

/* 窄屏只调整头部与间距，侧栏抽屉逻辑已全局生效 */
@media (max-width: 900px) {
  .brand {
    position: sticky;
    top: 0;
    z-index: 2;
    background: var(--xf-surface);
  }

  .header {
    height: 56px;
    padding: 0 12px;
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
    padding: 12px;
  }

  .content__inner {
    max-width: 100%;
  }
}

@media (max-width: 420px) {
  .header__tenant {
    display: none;
  }
}
</style>
