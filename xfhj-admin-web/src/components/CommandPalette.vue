<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { SearchOutlined } from '@ant-design/icons-vue'

export interface PaletteItem {
  key: string
  title: string
  path: string
  /** 一级分组名，结果里作为二级信息展示，避免两页同名时分不清 */
  group: string
}

const props = defineProps<{ open: boolean; items: PaletteItem[] }>()
const emit = defineEmits<{ (e: 'update:open', value: boolean): void; (e: 'select', path: string): void }>()

const keyword = ref('')
const active = ref(0)
const inputRef = ref<HTMLInputElement | null>(null)

/**
 * 匹配顺序：标题前缀 > 标题包含 > 路径包含 > 分组包含。
 * 不做拼音首字母——没有词库支撑，猜一半不如不做，免得用户搜不到还以为菜单不存在。
 */
const results = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return props.items
  return props.items
    .map((item) => {
      const title = item.title.toLowerCase()
      const score = title.startsWith(kw)
        ? 0
        : title.includes(kw)
          ? 1
          : item.path.toLowerCase().includes(kw)
            ? 2
            : item.group.toLowerCase().includes(kw)
              ? 3
              : -1
      return { item, score }
    })
    .filter((row) => row.score >= 0)
    .sort((a, b) => a.score - b.score)
    .map((row) => row.item)
})

watch(
  () => props.open,
  async (open) => {
    if (!open) return
    keyword.value = ''
    active.value = 0
    await nextTick()
    inputRef.value?.focus()
  }
)

watch(results, () => {
  active.value = 0
})

function close() {
  emit('update:open', false)
}

function choose(index: number) {
  const item = results.value[index]
  if (!item) return
  close()
  emit('select', item.path)
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    event.preventDefault()
    close()
    return
  }
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    active.value = Math.min(active.value + 1, results.value.length - 1)
    return
  }
  if (event.key === 'ArrowUp') {
    event.preventDefault()
    active.value = Math.max(active.value - 1, 0)
    return
  }
  if (event.key === 'Enter') {
    event.preventDefault()
    choose(active.value)
  }
}
</script>

<template>
  <div v-if="open" class="cmd" @click.self="close">
    <div class="cmd__panel" role="dialog" aria-modal="true" aria-label="搜索菜单">
      <div class="cmd__field">
        <SearchOutlined class="cmd__search-icon" />
        <input
          ref="inputRef"
          v-model="keyword"
          class="cmd__input"
          type="text"
          placeholder="搜索菜单：页面名、分组或路径"
          autocomplete="off"
          @keydown="onKeydown"
        />
        <span class="cmd__esc">Esc 关闭</span>
      </div>

      <ul v-if="results.length" class="cmd__list">
        <li
          v-for="(item, index) in results"
          :key="item.path"
          class="cmd__row"
          :class="{ 'cmd__row--active': index === active }"
          @mouseenter="active = index"
          @click="choose(index)"
        >
          <span class="cmd__title">{{ item.title }}</span>
          <span class="cmd__meta">{{ item.group }} · {{ item.path }}</span>
        </li>
      </ul>
      <p v-else class="cmd__empty">没有匹配的菜单，换个页面名或路径试试</p>

      <div class="cmd__footer">
        <span>↑↓ 选择</span>
        <span>Enter 跳转</span>
        <span>共 {{ results.length }} 项</span>
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
.cmd {
  position: fixed;
  inset: 0;
  z-index: 2000;
  display: flex;
  justify-content: center;
  align-items: flex-start;
  padding: var(--xf-gap-lg) var(--xf-gap-md) var(--xf-gap-md);
  background: var(--xf-mask);
}

.cmd__panel {
  display: flex;
  flex-direction: column;
  width: 520px;
  max-width: 100%;
  /* 31 个菜单全量列出时不占满整屏，留出底下的页面做参照 */
  max-height: min(100%, 520px);
  overflow: hidden;
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
  background: var(--xf-surface);
  box-shadow: var(--xf-shadow);
}

.cmd__field {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  padding: var(--xf-gap) var(--xf-gap-md);
  border-bottom: 1px solid var(--xf-border);
}

.cmd__search-icon {
  flex: none;
  font-size: var(--xf-font);
  color: var(--xf-text-3);
}

.cmd__input {
  flex: 1 1 auto;
  width: 0;
  min-width: 0;
  padding: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: var(--xf-font);
  color: var(--xf-text-1);

  &::placeholder {
    color: var(--xf-text-3);
  }
}

.cmd__esc {
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.cmd__list {
  flex: 1 1 auto;
  min-height: 0;
  margin: 0;
  padding: var(--xf-gap-2xs) 0;
  overflow-y: auto;
  list-style: none;
}

.cmd__row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap);
  padding: var(--xf-gap-xs) var(--xf-gap-md);
  cursor: pointer;

  &.cmd__row--active {
    background: var(--xf-primary-tint);
  }
}

.cmd__title {
  min-width: 0;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cmd__meta {
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  font-variant-numeric: tabular-nums;
}

.cmd__empty {
  margin: 0;
  padding: var(--xf-gap-xl) var(--xf-gap-md);
  text-align: center;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.cmd__footer {
  display: flex;
  justify-content: space-between;
  gap: var(--xf-gap);
  padding: var(--xf-gap-xs) var(--xf-gap-md);
  border-top: 1px solid var(--xf-border);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}
</style>
