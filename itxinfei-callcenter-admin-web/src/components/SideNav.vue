<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { ArrowDown, ArrowLeft, ArrowRight } from '@element-plus/icons-vue'
import {
  groupLeaves,
  type MenuGroup,
  type MenuLeaf
} from '@/consts/menu'
import { moduleIcon, type ModuleIconName } from '@/consts/brand'
import type { NavExpand } from '@/composables/useNavPrefs'
import BrandMark from '@/components/BrandMark.vue'

const props = defineProps<{
  groups: MenuGroup[]
  activePath: string
  expand: NavExpand
  collapsed: boolean
}>()

const emit = defineEmits<{
  (event: 'select', path: string): void
  (event: 'update:collapsed', value: boolean): void
}>()

const expanded = ref<string[]>([])

const currentGroupKey = computed(
  () =>
    props.groups.find((group) => groupLeaves(group).some((leaf) => leaf.path === props.activePath))?.key
)

/** 展开策略由设置决定：只开当前分组 / 全部展开 */
function syncExpanded() {
  if (props.collapsed) return
  if (props.expand === 'all') {
    expanded.value = props.groups.filter((group) => !group.path).map((group) => group.key)
    return
  }
  expanded.value = currentGroupKey.value ? [currentGroupKey.value] : []
}

watch(() => [props.expand, props.collapsed, currentGroupKey.value, props.groups.length], syncExpanded, {
  immediate: true
})

function isGroupActive(group: MenuGroup) {
  return group.path === props.activePath || groupLeaves(group).some((leaf) => leaf.path === props.activePath)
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

  // 展开后把分组标题留在视野内，避免长菜单把刚点的分组顶出可视区
  const head = event?.currentTarget as HTMLElement | undefined
  if (head) setTimeout(() => head.scrollIntoView({ block: 'nearest' }), 80)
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
        <BrandMark size="sm" />
        <span v-if="!collapsed" class="side__name">心飞呼叫</span>
      </div>
    </header>

    <nav class="side__body">
      <template v-if="!collapsed">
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
            <ArrowDown v-if="!group.path" class="side__caret" :class="{ 'is-open': expanded.includes(group.key) }" />
          </button>

          <div v-if="!group.path && expanded.includes(group.key)" class="side__children">
            <RouterLink
 v-for="leaf in group.items"
              :key="leaf.key"
              :to="leaf.path"
 class="side__item"
              :class="{ 'is-active': leaf.path === activePath }"
              @click="pick(leaf)"
            >
              <span class="side__item-text">{{ leaf.title }}</span>
            </RouterLink>
          </div>
        </section>
      </template>

      <template v-else>
        <el-tooltip v-for="group in groups" :key="`rail-${group.key}`" content="group.title" placement="right">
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
        </el-tooltip>
      </template>
    </nav>

    <footer class="side__foot">
      <button
 class="side__toggle"
 type="button"
        :aria-label="collapsed ? '展开侧栏' : '收起侧栏'"
        @click="emit('update:collapsed', !collapsed)"
      >
        <ArrowRight v-if="collapsed" class="side__toggle-icon" />
        <template v-else>
          <ArrowLeft class="side__toggle-icon" />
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
  padding: 0 var(--xf-gap);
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

.side__name {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.side__body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: var(--xf-gap-xs);
}

.side__group {
  padding: var(--xf-gap-hair) 0;
}

.side__group-head {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  width: 100%;
  height: 40px;
  padding: 0 var(--xf-gap-xs);
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-1);
  font-size: var(--xf-font-nav);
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
  /* 裸 SVG（element-plus icons）无内建尺寸，必须显式约束，否则撑满父容器（实测 174×174） */
  width: 1em;
  height: 1em;
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  transition: transform 0.15s ease;

  &.is-open {
    transform: rotate(180deg);
  }
}

.side__children {
  padding: var(--xf-gap-hair) 0 var(--xf-gap-xs);
}

.side__items {
  padding: 0;
}

.side__item {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-2xs);
  width: 100%;
  height: 36px;
  padding: 0 var(--xf-gap-xs) 0 calc(var(--xf-gap-lg) + var(--xf-gap));
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  color: var(--xf-text-2);
  font-size: var(--xf-font-nav);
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
}

.side__item-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.side__rail-item {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  margin: var(--xf-gap-hair) auto;
  border: none;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  font-size: var(--xf-font-sm);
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
  padding: var(--xf-gap-xs);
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
  font-size: var(--xf-font-xs);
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
  width: 1em;
  height: 1em;
  flex: none;
  font-size: var(--xf-font-xs);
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
