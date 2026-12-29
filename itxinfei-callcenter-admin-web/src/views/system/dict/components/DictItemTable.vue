<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import type { DictItem } from '@/apis/systemDict'
import { xfTagType } from '@/consts/status'

defineProps<{
  items: DictItem[]
  loading: boolean
  /** 窄表（视口 < 1520）：只留编码/名称/语言/操作 */
  isNarrowTable: boolean
  emptyDescription: string
  keyword: string
  currentCode: string
  itemLoadError: boolean
  localeLabel: (row: DictItem) => string
}>()

const emit = defineEmits<{
  (e: 'edit', row: DictItem): void
  (e: 'toggle-stop', row: DictItem): void
  (e: 'remove', row: DictItem): void
  (e: 'reset-search'): void
  (e: 'reload'): void
  (e: 'add-first'): void
}>()
</script>

<template>
  <el-table :data="items" v-loading="loading" row-key="id" size="small">
    <el-table-column v-if="isNarrowTable" prop="code" label="字典编码" width="150" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" prop="name" label="字典名称" width="170" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="语言" width="90">
      <template #default="{ row }">
        {{ localeLabel(row as DictItem) }}
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="操作" width="160">
      <template #default="{ row }">
        <div class="action-cell">
          <a v-permission="'SYSTEM_DICT_SAVE'" @click="emit('edit', row as DictItem)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item
                  v-permission="'SYSTEM_DICT_STOP'"
                  key="stop"
                  @click="emit('toggle-stop', row as DictItem)"
                >
                  <span :class="{ 'danger-link': !row.isStop }">{{ row.isStop ? '启用' : '停用' }}</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a v-permission="'SYSTEM_DICT_DELETE'" class="danger-link" @click="emit('remove', row as DictItem)">删除</a>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="code" label="字典编码" width="230" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="name" label="字典名称" width="260" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="语言" width="100">
      <template #default="{ row }">
        {{ localeLabel(row as DictItem) }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="sortNum" label="排序" width="80" align="right">
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="状态" width="100">
      <template #default="{ row }">
        <el-tag :type="xfTagType(row.isStop ? 'default' : 'green')">
          {{ row.isStop ? '停用' : '启用' }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="note" label="备注" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="操作" width="170">
      <template #default="{ row }">
        <div class="action-cell">
          <a v-permission="'SYSTEM_DICT_SAVE'" @click="emit('edit', row as DictItem)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item
                  v-permission="'SYSTEM_DICT_STOP'"
                  key="stop"
                  @click="emit('toggle-stop', row as DictItem)"
                >
                  <span :class="{ 'danger-link': !row.isStop }">{{ row.isStop ? '启用' : '停用' }}</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a v-permission="'SYSTEM_DICT_DELETE'" class="danger-link" @click="emit('remove', row as DictItem)">删除</a>
        </div>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState :description="emptyDescription">
        <template #action>
          <a v-if="itemLoadError" @click="emit('reload')">重新加载</a>
          <a v-else-if="keyword" @click="emit('reset-search')">清空搜索</a>
          <a v-else-if="currentCode" v-permission="'SYSTEM_DICT_SAVE'" @click="emit('add-first')">新增第一条字典项</a>
        </template>
      </EmptyState>
    </template>
  </el-table>
</template>

<style scoped lang="less">
@import './dict-shared.less';

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
