<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { CloseOutlined, DownOutlined, SearchOutlined, StarFilled } from '@ant-design/icons-vue'
import { groupLeaves, type MenuGroup, type MenuLeaf, type MenuSection } from '@/consts/menu'
import { brandAsset, moduleIcon, type ModuleIconName } from '@/consts/brand'
import type { NavExpand } from '@/composables/useNavPrefs'

const props = defineProps<{
  open: boolean
  groups: MenuGroup[]
  activePath: string
  favorites: string[]
  expand: NavExpand
}>()

const emit = defineEmits<{
  (event: 'close'): void
  (event: 'select', path: string): void
}>()

const panelEl = ref<HTMLElement | null>(null)
const bodyEl = ref<HTMLElement | null>(null)
const keyword = ref('')
const expanded = ref<string[]>([])
const logoMark = brandAsset('logo-mark-white.png')

const favoriteSet = computed(() => new Set(props.favorites))

const favoriteLeaves = computed(() =>
  props.groups.flatMap(groupLeaves).filter((leaf) => favoriteSet.value.has(leaf.path))
)

const currentGroupKey = computed(
  () => props.groups.find((group) => groupLeaves(group).some((leaf) => leaf.path === props.activePath))?.key
)

/** 搜索：按页面名过滤，命中后按分组归堆 */
const searchGroups = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  if (!text) return []
  return props.groups
    .map((group) => ({
      key: group.key,
      title: group.title,
      items: groupLeaves(group).filter((leaf) => leaf.title.toLowerCase().includes(text))
    }))
    .filter((group) => group.items.length > 0)
})

function sectionsOf(group: MenuGroup): MenuSection[] {
  if (group.sections?.length) return group.sections
  return [{ key: 'all', title: '', items: group.items ?? [] }]
}

function iconOf(name?: ModuleIconName) {
  return name ? moduleIcon(name) : ''
}

function toggle(groupKey: string) {
  expanded.value = expanded.value.includes(groupKey)
    ? expanded.value.filter((key) => key !== groupKey)
    : [...expanded.value, groupKey]
}

function pick(leaf: MenuLeaf) {
  emit('select', leaf.path)
}

function jump(path?: string) {
  if (path) emit('select', path)
}

function close() {
  emit('close')
}

function scrollActiveIntoView() {
  const active = bodyEl.value?.querySelector<HTMLElement>('.is-active')
  if (active && typeof active.scrollIntoView === 'function') {
    active.scrollIntoView({ block: 'center' })
  }
}

watch(
  () => props.open,
  (open) => {
    document.body.style.overflow = open ? 'hidden' : ''
    if (!open) return
    keyword.value = ''
    expanded.value = props.expand === 'all' ? props.groups.map((group) => group.key) : currentGroupKey.value ? [currentGroupKey.value] : []
    nextTick(() => {
      panelEl.value?.focus()
      scrollActiveIntoView()
    })
  }
)

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && props.open) close()
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  document.body.style.overflow = ''
})
</script>

<template>
  <div class="navdrawer" :class="{ 'is-open': open }">
    <div class="navdrawer__mask" aria-hidden="true" @click="close" />
    <aside
      ref="panelEl"
      class="navdrawer__panel"
      role="dialog"
      aria-modal="true"
      aria-label="主菜单"
      tabindex="-1"
    >
      <header class="navdrawer__head">
        <div class="brand">
          <div class="brand__mark">
            <img :src="logoMark" alt="心飞呼叫" />
          </div>
          <span class="brand__name">心飞呼叫</span>
        </div>
        <button class="navdrawer__close" type="button" aria-label="关闭菜单" @click="close">
          <CloseOutlined />
        </button>
      </header>

      <div class="navdrawer__search">
        <a-input v-model:value="keyword" allow-clear placeholder="搜索菜单">
          <template #prefix><SearchOutlined /></template>
        </a-input>
      </div>

      <div ref="bodyEl" class="navdrawer__body">
        <template v-if="!keyword">
          <div v-if="favoriteLeaves.length" class="navdrawer__fav">
            <p class="navdrawer__section">常用</p>
            <button
              v-for="leaf in favoriteLeaves"
              :key="`fav-${leaf.key}`"
              class="navdrawer__item is-fav"
              :class="{ 'is-active': leaf.path === activePath }"
              type="button"
              @click="pick(leaf)"
            >
              <StarFilled class="navdrawer__star" />
              {{ leaf.title }}
            </button>
          </div>

          <section v-for="group in groups" :key="group.key" class="navdrawer__group">
            <button
              v-if="!group.path"
              class="navdrawer__group-head"
              type="button"
              :aria-expanded="expanded.includes(group.key)"
              @click="toggle(group.key)"
            >
              <img
                v-if="group.icon"
                class="navdrawer__icon"
                :src="iconOf(group.icon)"
                alt=""
                aria-hidden="true"
              />
              <span class="navdrawer__group-title">{{ group.title }}</span>
              <DownOutlined
                class="navdrawer__caret"
                :class="{ 'is-open': expanded.includes(group.key) }"
              />
            </button>
            <button
              v-else
              class="navdrawer__group-head is-leaf"
              :class="{ 'is-active': group.path === activePath }"
              type="button"
              @click="jump(group.path)"
            >
              <img
                v-if="group.icon"
                class="navdrawer__icon"
                :src="iconOf(group.icon)"
                alt=""
                aria-hidden="true"
              />
              <span class="navdrawer__group-title">{{ group.title }}</span>
            </button>

            <div v-if="!group.path && expanded.includes(group.key)" class="navdrawer__items">
              <template v-for="section in sectionsOf(group)" :key="section.key">
                <p v-if="section.title" class="navdrawer__section">{{ section.title }}</p>
                <button
                  v-for="leaf in section.items"
                  :key="`${section.key}-${leaf.key}`"
                  class="navdrawer__item"
                  :class="{ 'is-active': leaf.path === activePath }"
                  type="button"
                  @click="pick(leaf)"
                >
                  {{ leaf.title }}
                </button>
              </template>
            </div>
          </section>
        </template>

        <template v-else>
          <p v-if="!searchGroups.length" class="navdrawer__empty">没有匹配的菜单</p>
          <section v-for="group in searchGroups" :key="`search-${group.key}`" class="navdrawer__group">
            <p class="navdrawer__section">{{ group.title }}</p>
            <button
              v-for="leaf in group.items"
              :key="`search-${leaf.key}`"
              class="navdrawer__item"
              :class="{ 'is-active': leaf.path === activePath }"
              type="button"
              @click="pick(leaf)"
            >
              {{ leaf.title }}
            </button>
          </section>
        </template>
      </div>
    </aside>
  </div>
</template>

<style scoped lang="less">
.navdrawer__mask {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: var(--xf-mask);
  opacity: 0;
  visibility: hidden;
  transition: opacity 0.2s ease, visibility 0.2s ease;
}

.navdrawer.is-open .navdrawer__mask {
  opacity: 1;
  visibility: visible;
}

.navdrawer__panel {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 1001;
  display: flex;
  flex-direction: column;
  width: 240px;
  background: var(--xf-surface);
  border-right: 1px solid var(--xf-border);
  box-shadow: var(--xf-shadow);
  outline: none;
  visibility: hidden;
  transform: translateX(-100%);
  transition: transform 0.2s ease, visibility 0.2s ease;

  &:focus-visible {
    outline: none;
  }
}

.navdrawer.is-open .navdrawer__panel {
  visibility: visible;
  transform: translateX(0);
}

.navdrawer__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 64px;
  padding: 0 12px 0 18px;
  border-bottom: 1px solid var(--xf-border);
}

.brand {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  overflow: hidden;
  white-space: nowrap;

  &__mark {
    display: grid;
    place-items: center;
    width: 28px;
    height: 28px;
    flex: 0 0 28px;
    border-radius: var(--xf-radius-sm);
    background: var(--xf-primary);

    img {
      width: 20px;
      height: 20px;
      object-fit: contain;
    }
  }

  &__name {
    font-size: 16px;
    font-weight: 600;
    color: var(--xf-text-1);
  }
}

.navdrawer__close {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-2);
  font-size: 14px;
  cursor: pointer;

  &:hover {
    background: var(--xf-bg);
    color: var(--xf-text-1);
  }
}

.navdrawer__search {
  padding: 12px 12px 8px;
}

.navdrawer__body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 0 8px 16px;
}

.navdrawer__fav {
  padding: 4px 0 8px;
  border-bottom: 1px solid var(--xf-border);
}

.navdrawer__group {
  padding: 4px 0;
}

.navdrawer__group-head {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  width: 100%;
  height: 40px;
  padding: 0 8px;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-1);
  font-size: 14px;
  font-weight: 600;
  text-align: left;
  cursor: pointer;

  &:hover {
    background: var(--xf-bg);
  }

  &.is-leaf.is-active {
    color: var(--xf-primary-ink);
  }
}

.navdrawer__icon {
  width: 18px;
  height: 18px;
  flex: 0 0 18px;
  object-fit: contain;
}

.navdrawer__group-title {
  flex: 1;
  min-width: 0;
}

.navdrawer__caret {
  font-size: 10px;
  color: var(--xf-text-3);
  transition: transform 0.15s ease;

  &.is-open {
    transform: rotate(180deg);
  }
}

.navdrawer__items {
  padding: 2px 0 6px;
}

.navdrawer__section {
  margin: 0;
  padding: 8px 8px 4px 16px;
  font-size: 12px;
  line-height: 18px;
  font-weight: 600;
  color: var(--xf-text-3);
}

.navdrawer__item {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-2xs);
  width: 100%;
  height: 36px;
  padding: 0 8px 0 16px;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-2);
  font-size: 14px;
  text-align: left;
  cursor: pointer;

  &:hover {
    background: var(--xf-bg);
    color: var(--xf-text-1);
  }

  &.is-active {
    background: var(--xf-primary-tint);
    color: var(--xf-primary-ink);
    font-weight: 600;
  }
}

.navdrawer__star {
  font-size: 12px;
  color: var(--xf-primary);
}

.navdrawer__empty {
  margin: 0;
  padding: 24px 8px;
  font-size: 13px;
  color: var(--xf-text-3);
  text-align: center;
}
</style>
