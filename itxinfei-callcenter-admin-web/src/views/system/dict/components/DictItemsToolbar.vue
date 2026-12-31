<script setup lang="ts">
import { Plus, Search } from '@element-plus/icons-vue'
import type { DictTypeNode } from '@/apis/systemDict'

/**
 * 右侧字典项区顶部的标题条与筛选条（多根节点：header + filters，直接落在 .dict-items 里）。
 * 操作全部抛回父页处理。
 */
defineProps<{
  currentType: DictTypeNode | null
  currentCode: string
  total: number
}>()

const keyword = defineModel<string>('keyword', { required: true })

const emit = defineEmits<{
  (e: 'remove-type'): void
  (e: 'edit-type'): void
  (e: 'add-item'): void
  (e: 'search'): void
  (e: 'reset'): void
}>()
</script>

<template>
  <header class="dict-head">
    <div class="dict-head__info">
      <div class="dict-head__line">
        <span class="dict-head__title">{{ currentType?.dictTypeName || '未选择字典类型' }}</span>
        <span v-if="currentCode" class="dict-head__code">{{ currentCode }}</span>
      </div>
      <p class="dict-head__sub">
        {{ currentType?.note || '左侧选类型，右侧管理该类型下的字典项' }}
        <span v-if="currentCode">· 共 {{ total }} 项</span>
      </p>
    </div>
    <div class="dict-head__actions">
      <el-tooltip :content="currentType && !currentType.delEnabled ? '该类型未开启「允许删除」，在编辑类型里开启后才能删' : ''">
        <el-button
          v-permission="'SYSTEM_DICT_TYPE_DELETE'"
          danger
          :disabled="!currentType || !currentType.delEnabled"
          @click="emit('remove-type')"
        >
          删除类型
        </el-button>
      </el-tooltip>
      <el-button v-permission="'SYSTEM_DICT_TYPE_UPDATE'" :disabled="!currentType" @click="emit('edit-type')">
        编辑类型
      </el-button>
      <el-button v-permission="'SYSTEM_DICT_SAVE'" type="primary" :disabled="!currentCode" @click="emit('add-item')">
        <Plus />
        新增字典项
      </el-button>
    </div>
  </header>

  <div class="dict-filters">
    <el-input
      v-model="keyword"
      clearable
      placeholder="搜索编码或名称：英文搜编码，中文搜名称"
      class="dict-filters__input"
      @keyup.enter="emit('search')"
    >
      <template #prefix>
        <Search />
      </template>
    </el-input>
    <el-button @click="emit('search')">查询</el-button>
    <el-button :disabled="!keyword" @click="emit('reset')">重置</el-button>
  </div>
</template>

<style scoped lang="less">
.dict-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--xf-gap);
  flex-wrap: wrap;
}

.dict-head__info {
  min-width: 0;
}

.dict-head__line {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  flex-wrap: wrap;
}

.dict-head__title {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.dict-head__code {
  padding: 0 var(--xf-gap-xs);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-xs);
  background: var(--xf-bg);
  font-size: var(--xf-font-xs);
  line-height: 20px;
  color: var(--xf-text-2);
}

.dict-head__sub {
  margin: var(--xf-gap-2xs) 0 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.dict-head__actions {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  flex-wrap: wrap;
}

.dict-filters {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  flex-wrap: wrap;
}

.dict-filters__input {
  flex: 0 1 300px;
  min-width: 220px;
}

@media (max-width: 1200px) {
  .dict-filters__input {
    flex: 1 1 100%;
  }
}
</style>
