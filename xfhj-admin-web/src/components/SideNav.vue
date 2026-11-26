<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { DownOutlined, LeftOutlined, RightOutlined, StarFilled } from '@ant-design/icons-vue'
import {
  groupLeaves,
  type MenuGroup,
  type MenuLeaf
} from '@/consts/menu'
import { brandAsset, moduleIcon, type ModuleIconName } from '@/consts/brand'
import type { NavExpand } from '@/composables/useNavPrefs'

const props = defineProps<{
  groups: MenuGroup[]
  activePath: string
  favorites: string[]
  expand: NavExpand
  collapsed: boolean
}>()

const emit = defineEmits<{
  (event: 'select', path: string): void
  (event: 'update:collapsed', value: boolean): void
}>()

const logoMark = brandAsset('logo-mark-white.png')
const expanded = ref<string[]>([])
/** 分区默认只开当前页所在的那一段，避免分组一展开就 18 行铺满侧栏 */
const openSections = ref<string[]>([])

const favoriteSet = computed(() => new Set(props.favorites))

const favoriteLeaves = computed(() =>
  props.groups.flatMap(groupLeaves).filter((leaf) => favoriteSet.value.has(leaf.path))
)

const currentGroupKey = computed(
  () =>
    props.groups.find((group) => groupLeaves(group).some((leaf) => leaf.path === props.activePath))?.key
)

const sectionKeysOfActive = computed(() => {
  const group = props.groups.find((item) =>
    groupLeaves(item).some((leaf) => leaf.path === props.activePath)
  )
  if (!group?.sections?.length) return []
  return group.sections
    .filter((section) => section.items.some((leaf) => leaf.path === props.activePath))
    .map((section) => section.key)
})

/** 展开策略由设置决定：只开当前分组 / 全部展开 */
function syncExpanded() {
  if (props.collapsed) return
  if (props.expand === 'all') {
    const groups = props.groups.filter((group) => !group.path)
    expanded.value = groups.map((group) => group.key)
    openSections.value = groups.flatMap((group) => (group.sections ?? []).map((section) => section.key))
    return
  }
  expanded.value = currentGroupKey.value ? [currentGroupKey.value] : []
  openSections.value = [...sectionKeysOfActive.value]
}

watch(() => [props.expand, props.collapsed, currentGroupKey.value, props.groups.length], syncExpanded, {
  immediate: true
})

function isGroupActive(group: MenuGroup) {
  return group.path === props.activePath || groupLeaves(group).some((leaf) => leaf.path === props.activePath)
}

function sectionsOf(group: MenuGroup) {
  if (group.sections?.length) return group.sections
  return [{ key: 'all', title: '', items: group.items ?? [] }]
}

function iconOf(name?: ModuleIconName) {
  return name ? moduleIcon(name) : ''
}

function toggle(group: MenuGroup, event?: MouseEvent) {
  if (props.collapsed) {
    emit('update:collapsed', false)
    expanded.value = [group.key]
    return
  }
  if (group.path) {
    emit('select', group.path)
    return
  }
  const open = expanded.value.includes(group.key)
  const onlyCurrent = props.expand !== 'all'
  expanded.value = open
    ? expanded.value.filter((key) => key !== group.key)
    : onlyCurrent
      ? [group.key]
      : [...expanded.value, group.key]

  // 新展开的分组里，只开当前页所在的分区
  if (!open && group.sections?.length) {
    const active = group.sections
      .filter((section) => section.items.some((leaf) => leaf.path === props.activePath))
      .map((section) => section.key)
    openSections.value = active.length ? active : [group.sections[0].key]
  }

  // 展开后把分组标题留在视野内，避免长菜单把刚点的分组顶出可视区
  const head = event?.currentTarget as HTMLElement | undefined
  if (head) setTimeout(() => head.scrollIntoView({ block: 'nearest' }), 80)
}

function toggleSection(key: string) {
  openSections.value = openSections.value.includes(key)
    ? openSections.value.filter((item) => item !== key)
    : [...openSections.value, key]
}

function pick(leaf: MenuLeaf) {
  emit('select', leaf.path)
}
</script>

<template>
  <aside
    class="side"
    :class="{ 'is-collapsed': collapsed }"
    aria-label="主导航"
  >
    <header class="side__head">
      <div class="side__brand">
        <div class="side__mark">
          <img :src="logoMark" alt="心飞呼叫" />
        </div>
        <span v-if="!collapsed" class="side__name">心飞呼叫</span>
      </div>
    </header>

    <nav class="side__body">
      <template v-if="!collapsed">
        <div v-if="favoriteLeaves.length" class="side__fav">
          <p class="side__label">常用</p>
          <RouterLink
            v-for="leaf in favoriteLeaves"
            :key="`fav-${leaf.key}`"
            :to="leaf.path"
            class="side__item is-fav"
            :class="{ 'is-active': leaf.path === activePath }"
            @click="pick(leaf)"
          >
            <StarFilled class="side__star" />
            <span class="side__item-text">{{ leaf.title }}</span>
          </RouterLink>
        </div>

        <section v-for="group in groups" :key="group.key" class="side__group">
          <button
            class="side__group-head"
            :class="{ 'is-open': expanded.includes(group.key), 'is-active': isGroupActive(group) }"
            type="button"
            :aria-expanded="group.path ? undefined : expanded.includes(group.key)"
            @click="toggle(group, $event)"
          >
            <img v-if="group.icon" class="side__icon" :src="iconOf(group.icon)" alt="" aria-hidden="true" />
            <span class="side__group-title">{{ group.title }}</span>
            <DownOutlined v-if="!group.path" class="side__caret" :class="{ 'is-open': expanded.includes(group.key) }" />
          </button>

          <div v-if="!group.path && expanded.includes(group.key)" class="side__children">
            <template v-for="section in sectionsOf(group)" :key="section.key">
              <button
                v-if="section.title"
                class="side__section"
                :class="{ 'is-open': openSections.includes(section.key) }"
                type="button"
                :aria-expanded="openSections.includes(section.key)"
                @click="toggleSection(section.key)"
              >
                <span class="side__section-title">{{ section.title }}</span>
                <DownOutlined class="side__caret" :class="{ 'is-open': openSections.includes(section.key) }" />
              </button>
              <div v-if="!section.title || openSections.includes(section.key)" class="side__items">
                <RouterLink
                  v-for="leaf in section.items"
                  :key="`${section.key}-${leaf.key}`"
                  :to="leaf.path"
                  class="side__item"
                  :class="{ 'is-active': leaf.path === activePath }"
                  @click="pick(leaf)"
                >
                  <span class="side__item-text">{{ leaf.title }}</span>
                </RouterLink>
              </div>
            </template>
          </div>
        </section>
      </template>

      <template v-else>
        <a-tooltip v-for="group in groups" :key="`rail-${group.key}`" :title="group.title" placement="right">
          <button
            class="side__rail-item"
            :class="{ 'is-active': isGroupActive(group) }"
            type="button"
            :aria-label="group.title"
            @click="toggle(group)"
          >
            <img v-if="group.icon" class="side__icon" :src="iconOf(group.icon)" alt="" aria-hidden="true" />
            <span v-else class="side__rail-text">{{ group.title.slice(0, 1) }}</span>
          </button>
        </a-tooltip>
      </template>
    </nav>

    <footer class="side__foot">
      <button
        class="side__toggle"
        type="button"
        :aria-label="collapsed ? '展开侧栏' : '收起侧栏'"
        @click="emit('update:collapsed', !collapsed)"
      >
        <RightOutlined v-if="collapsed" class="side__toggle-icon" />
        <template v-else>
          <LeftOutlined class="side__toggle-icon" />
          <span class="side__toggle-text">收起侧栏</span>
        </template>
      </button>
    </footer>
  </aside>
</template>

<style scoped lang="less">
.side {
  position: relative;
  display: flex;
  flex-direction: column;
  flex: none;
  width: 240px;
  height: 100vh;
  background: var(--xf-surface);
  transition: width 0.22s cubic-bezier(0.22, 0.61, 0.36, 1);
  overflow: hidden;

  /* 右侧分隔线用 1px 伪元素而不是 border：border 会吃掉内容盒 1px，收起态 logo 会偏 1px */
  &::after {
    content: '';
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    width: 1px;
    background: var(--xf-border);
    pointer-events: none;
  }

  &.is-collapsed {
    width: 64px;

    .side__head {
      justify-content: center;
      padding: 0;
    }
  }
}

.side__head {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 64px;
  padding: 0 12px;
  flex: none;

  /* 同理：1px 边框会让 28px 的 logo 上下各差 0.5px，改用伪元素后正好居中 */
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

.side__brand {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
  white-space: nowrap;
}

.side__mark {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  flex: none;
  border-radius: var(--xf-radius-sm);
  background: var(--xf-primary);

  img {
    /* 源图自带约 14% 透明边，20px 显得发虚；放到 24px 才在蓝底里视觉居中 */
    width: 24px;
    height: 24px;
    object-fit: contain;
  }
}

.side__name {
  font-size: 16px;
  font-weight: 600;
  color: var(--xf-text-1);
}

.side__body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 8px;
}

.side__label {
  margin: 0;
  padding: 8px 8px 4px;
  font-size: 12px;
  line-height: 18px;
  font-weight: 600;
  color: var(--xf-text-3);
}

.side__fav {
  padding-bottom: 8px;
  margin-bottom: 4px;
  border-bottom: 1px solid var(--xf-border);
}

.side__group {
  padding: 2px 0;
}

.side__group-head {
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
  transition: background-color 0.15s ease, color 0.15s ease;

  &:hover {
    background: var(--xf-bg);
  }

  /* 按下即反馈：不等松手才变色 */
  &:active {
    background: var(--xf-primary-tint);
  }

  &.is-active {
    color: var(--xf-primary-ink);
  }
}

.side__icon {
  width: 18px;
  height: 18px;
  flex: 0 0 18px;
  object-fit: contain;
}

.side__group-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}

.side__caret {
  font-size: 10px;
  color: var(--xf-text-3);
  transition: transform 0.15s ease;

  &.is-open {
    transform: rotate(180deg);
  }
}

.side__children {
  padding: 2px 0 6px;
}

.side__section {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-2xs);
  width: 100%;
  height: 32px;
  padding: 0 8px 0 36px;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-3);
  font-size: 13px;
  font-weight: 600;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;

  &:hover {
    background: var(--xf-bg);
    color: var(--xf-text-2);
  }

  &:active {
    background: var(--xf-primary-tint);
  }

  &.is-open {
    color: var(--xf-text-2);
  }
}

.side__section-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.side__items {
  padding: 0;
}

.side__item {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-2xs);
  width: 100%;
  height: 34px;
  padding: 0 8px 0 44px;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-2);
  font-size: 14px;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;

  &:hover {
    background: var(--xf-bg);
    color: var(--xf-text-1);
  }

  &:active {
    background: var(--xf-primary-tint);
  }

  &.is-active {
    background: var(--xf-primary-tint);
    color: var(--xf-primary-ink);
    font-weight: 600;
  }

  &.is-fav {
    padding-left: 8px;
  }
}

.side__item-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.side__star {
  font-size: 12px;
  color: var(--xf-primary);
}

.side__rail-item {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  margin: 2px auto;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  font-size: 13px;
  color: var(--xf-text-2);
  cursor: pointer;
  transition: background-color 0.15s ease;

  &:hover {
    background: var(--xf-bg);
  }

  &:active {
    background: var(--xf-primary-tint);
  }

  &.is-active {
    background: var(--xf-primary-tint);
  }
}

.side__rail-text {
  overflow: hidden;
}

.side__foot {
  flex: none;
  padding: 8px;
  border-top: 1px solid var(--xf-border);
}

.side__toggle {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--xf-gap-2xs);
  width: 100%;
  height: 32px;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-3);
  font-size: 12px;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;

  &:hover {
    background: var(--xf-bg);
    color: var(--xf-text-1);
  }

  &:active {
    background: var(--xf-primary-tint);
  }
}

.side__toggle-icon {
  font-size: 12px;
}

/* 减少动效：只去掉宽度滑动，状态切换仍即时可见 */
@media (prefers-reduced-motion: reduce) {
  .side {
    transition: none;
  }

  .side__caret {
    transition: none;
  }
}
</style>
