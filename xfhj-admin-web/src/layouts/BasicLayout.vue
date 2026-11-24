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
const collapsed = ref(false)
const isMobile = ref(window.innerWidth <= 900)
const mobileMenuOpen = ref(false)
const tenantInfo = ref<PlatformTenant | null>(null)
const scoped = ref(isTenantScope())
const logoMark = brandAsset('logo-mark-white.png')
const avatarDefault = brandAsset('avatar-default.png')

const siderCollapsed = computed(() => (isMobile.value ? !mobileMenuOpen.value : collapsed.value))
const siderCollapsedWidth = computed(() => (isMobile.value ? 0 : 64))
const showBrandText = computed(() => (isMobile.value ? mobileMenuOpen.value : !collapsed.value))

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
  if (!isMobile.value) {
    // 桌面端展开后恢复默认展开的分组
    setTimeout(() => {
      openKeys.value = [...DEFAULT_OPEN_KEYS]
    }, 0)
  }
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

function onMenuClick({ key }: { key: string | number }) {
  mobileMenuOpen.value = false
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
    <a-layout-sider
      :collapsed="siderCollapsed"
      :collapsed-width="siderCollapsedWidth"
      :width="220"
      class="layout__sider"
      :class="{ 'is-mobile-open': mobileMenuOpen }"
      :trigger="null"
    >
      <div class="brand">
        <div class="brand__mark">
          <img :src="logoMark" alt="心飞呼叫" />
        </div>
        <span v-if="showBrandText" class="brand__name">心飞呼叫</span>
      </div>
      <a-menu
        v-model:openKeys="openKeys"
        :selected-keys="selectedKeys"
        mode="inline"
        :items="menuItems"
        class="layout__menu"
        @click="onMenuClick"
      />
    </a-layout-sider>

    <div v-if="isMobile && mobileMenuOpen" class="layout__mask" @click="mobileMenuOpen = false" />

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

.layout__sider {
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: blur(18px);
  border-right: 1px solid var(--xf-border);
}

.layout__mask {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: rgba(7, 21, 40, 0.44);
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
    box-shadow: 0 4px 12px rgba(47, 107, 255, 0.28);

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
  border-inline-end: none !important;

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
  background: rgba(255, 255, 255, 0.72);
  backdrop-filter: blur(14px);
  border-bottom: 1px solid var(--xf-border);

  &__collapse {
    display: grid;
    place-items: center;
    width: 32px;
    height: 32px;
    border: none;
    border-radius: 8px;
    background: transparent;
    color: var(--xf-text-2);
    font-size: 18px;
    cursor: pointer;

    &:hover {
      background: rgba(47, 107, 255, 0.08);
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
      background: rgba(15, 23, 42, 0.04);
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

/* 窄屏把侧栏改成覆盖抽屉，正文不再被 220px 侧栏挤窄 */
@media (max-width: 900px) {
  .layout__sider {
    position: fixed;
    inset: 0 auto 0 0;
    z-index: 1001;
    width: 220px !important;
    min-width: 220px !important;
    max-width: 220px !important;
    overflow-y: auto;
    visibility: hidden;
    pointer-events: none;
    transform: translateX(-100%);
    transition: transform 0.2s ease;
    box-shadow: 8px 0 24px rgba(15, 23, 42, 0.12);
  }

  .layout__sider.is-mobile-open {
    visibility: visible;
    pointer-events: auto;
    transform: translateX(0);
  }

  .brand {
    position: sticky;
    top: 0;
    z-index: 2;
    background: #ffffff;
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
