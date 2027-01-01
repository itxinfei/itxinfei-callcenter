<script setup lang="ts">
import { Plus, Search } from '@element-plus/icons-vue'
import EmptyState from '@/components/EmptyState.vue'
import type { DictTypeNode } from '@/apis/systemDict'
import type { FlatType } from './dictTypes'

defineProps<{
  /** 全量类型（含层级），只用于显示总数 */
  flatTypes: FlatType[]
  /** 过滤后的可见类型（含层级） */
  visibleTypes: FlatType[]
  typeLoading: boolean
  typeLoadError: boolean
  currentCode: string
  depthClass: (depth: number) => string
}>()

const typeKeyword = defineModel<string>('typeKeyword', { required: true })

const emit = defineEmits<{
  (e: 'select', node: DictTypeNode): void
  (e: 'add'): void
  (e: 'reload'): void
  (e: 'clear-keyword'): void
}>()
</script>

<template>
  <aside class="dict-types">
    <header class="dict-types__head">
      <div>
        <p class="dict-types__title">字典类型</p>
        <p class="dict-types__hint">{{ flatTypes.length }} 个类型 · {{ visibleTypes.length }} 个可见</p>
      </div>
      <el-tooltip content="新增字典类型">
        <el-button v-permission="'SYSTEM_DICT_TYPE_ADD'" link aria-label="新增字典类型" @click="emit('add')">
          <Plus />
        </el-button>
      </el-tooltip>
    </header>

    <el-input v-model="typeKeyword" clearable placeholder="搜索类型名称或编码" class="dict-types__search">
      <template #prefix>
        <Search />
      </template>
    </el-input>

    <div class="dict-types__list">
      <p v-if="typeLoading" class="dict-types__loading">加载中…</p>
      <button
        v-for="entry in visibleTypes"
        :key="String(entry.node.id ?? entry.node.dictTypeCode)"
        type="button"
        class="dict-type"
        :class="[depthClass(entry.depth), { 'dict-type--active': entry.node.dictTypeCode === currentCode }]"
        @click="emit('select', entry.node)"
      >
        <span class="dict-type__name">{{ entry.node.dictTypeName || entry.node.dictTypeCode }}</span>
        <span class="dict-type__code">{{ entry.node.dictTypeCode }}</span>
      </button>
      <EmptyState
        v-if="!typeLoading && !visibleTypes.length"
        compact
        :description="
          typeLoadError
            ? '字典类型取不到，稍后重试'
            : typeKeyword
              ? '没有匹配的字典类型，换个关键词再试'
              : '还没有字典类型'
        "
      >
        <template #action>
          <a v-if="typeLoadError" @click="emit('reload')">重新加载</a>
          <a v-else-if="typeKeyword" @click="emit('clear-keyword')">清空搜索</a>
        </template>
      </EmptyState>
    </div>
  </aside>
</template>

<style scoped lang="less">
.dict-types {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  padding: var(--xf-gap-md);
  border-right: 1px solid var(--xf-border);
  background: var(--xf-surface);
}

.dict-types__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
}

.dict-types__title {
  margin: 0;
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
}

.dict-types__hint {
  margin: var(--xf-gap-2xs) 0 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.dict-types__search {
  width: 100%;
}

.dict-types__list {
  flex: 1;
  min-height: 0;
  max-height: 560px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  margin: 0;
  padding-right: var(--xf-gap-2xs);
}

.dict-types__loading {
  margin: 0;
  padding: var(--xf-gap-xs) var(--xf-gap);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.dict-type {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--xf-gap-2xs);
  width: 100%;
  padding: var(--xf-gap-xs) var(--xf-gap);
  border: 1px solid transparent;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  text-align: left;
  cursor: pointer;
  color: var(--xf-text-1);

  &:hover {
    background: var(--xf-primary-tint);
  }
}

.dict-type--d1 {
  padding-left: calc(var(--xf-gap-lg) + var(--xf-gap-xs));
}

.dict-type--d2 {
  padding-left: calc(var(--xf-gap-xl) + var(--xf-gap));
}

.dict-type--d3 {
  padding-left: calc(var(--xf-gap-xl) + var(--xf-gap-lg));
}

.dict-type--active {
  background: var(--xf-primary-tint);
  border-color: var(--xf-primary);
}

.dict-type__name {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-sm);
  line-height: 18px;
}

.dict-type__code {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-xs);
  line-height: 16px;
  color: var(--xf-text-3);
}

@media (max-width: 1200px) {
  .dict-types {
    border-right: 0;
    border-bottom: 1px solid var(--xf-border);
  }

  .dict-types__list {
    flex-direction: row;
    flex-wrap: nowrap;
    gap: var(--xf-gap-xs);
    max-height: none;
    overflow-x: auto;
    overflow-y: hidden;
    padding-bottom: var(--xf-gap-xs);
  }

  .dict-type {
    flex: 0 0 auto;
    width: auto;
    flex-direction: row;
    align-items: center;
    gap: var(--xf-gap-xs);
    padding: var(--xf-gap-xs) var(--xf-gap);
    white-space: nowrap;
  }

  .dict-type--d1,
  .dict-type--d2,
  .dict-type--d3 {
    padding-left: var(--xf-gap);
  }

  .dict-type__code {
    display: none;
  }
}
</style>
