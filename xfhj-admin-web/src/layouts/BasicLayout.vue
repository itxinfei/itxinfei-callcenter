<script setup lang="ts">
import { computed, h, onMounted, ref } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  DownOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  SwapOutlined,
  UserOutlined
} from '@ant-design/icons-vue'
import { menuTree, type MenuItem } from '@/consts/menu'
import { brandAsset, moduleIcon } from '@/consts/brand'
import { clearToken, exitTenantScope, getUser, isTenantScope } from '@/utils/auth'
import { logout } from '@/apis/auth'
import { getCurrentTenant, type PlatformTenant } from '@/apis/platform'

const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const tenantInfo = ref<PlatformTenant | null>(null)
const scoped = ref(isTenantScope())
const logoMark = brandAsset('logo-mark-white.png')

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

const openKeys = ref<string[]>(['calling', 'platform', 'ivr', 'system'])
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

onMounted(loadTenant)

function onMenuClick({ key }: { key: string | number }) {
  router.push(String(key))
}

function onExitScope() {
  exitTenantScope()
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
    message.success('已退出登录')
    router.push('/login')
  }
}
</script>

<template>
  <a-layout class="layout">
    <a-layout-sider
      v-model:collapsed="collapsed"
      :width="220"
      :collapsed-width="64"
      class="layout__sider"
      :trigger="null"
    >
      <div class="brand">
        <div class="brand__mark">
          <img :src="logoMark" alt="心飞呼叫" />
        </div>
        <span v-if="!collapsed" class="brand__name">心飞呼叫</span>
      </div>
      <a-menu
        v-model:openKeys="openKeys"
        :selected-keys="selectedKeys"
        mode="inline"
        :items="menuItems"
        :inline-collapsed="collapsed"
        class="layout__menu"
        @click="onMenuClick"
      />
    </a-layout-sider>

    <a-layout>
      <a-layout-header class="header">
        <button class="header__collapse" type="button" @click="collapsed = !collapsed">
          <MenuUnfoldOutlined v-if="collapsed" />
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
              <a-avatar :size="28" :style="{ backgroundColor: '#2f6bff' }">
                <template #icon><UserOutlined /></template>
              </a-avatar>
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
</style>
