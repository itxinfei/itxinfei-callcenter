<script setup lang="ts">
import type { VoiceFile } from '@/apis/voice'
import EmptyState from '@/components/EmptyState.vue'
import { useViewport } from '@/composables/useViewport'
import { formatDuration, purposeLabel } from './voice-shared'

const props = defineProps<{
  list: VoiceFile[]
  loading: boolean
  loadError: boolean
  hasFilter: boolean
  emptyText: string
}>()

const emit = defineEmits<{
  (e: 'edit', row: VoiceFile): void
  (e: 'toggle', row: VoiceFile, enabled: boolean): void
  (e: 'preview', row: VoiceFile): void
  (e: 'remove', row: VoiceFile): void
  (e: 'reload'): void
  (e: 'reset'): void
  (e: 'create'): void
}>()

/** 1200 以下内容区不到 960：收掉「格式/文件ID」，名称列加省略号，避免长文件名把表格撑出横向滚动 */
const { isMobile } = useViewport()
const { isMobile: isNarrowTable } = useViewport(1200)
</script>

<template>
  <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="文件名称" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="用途" width="90">
        <template #default="{ row }">
        <el-tag>{{ purposeLabel(row.purpose) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="时长" width="70" align="right">
        <template #default="{ row }">
        {{ formatDuration(row.duration) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="70">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => emit('toggle', row, checked)"
        inline-prompt />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="140">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="emit('edit', row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-if="row.fileId" key="preview" @click="emit('preview', row)">试听</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="emit('remove', row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="文件名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="用途">
        <template #default="{ row }">
        <el-tag>{{ purposeLabel(row.purpose) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="格式">
        <template #default="{ row }">
        {{ row.format ? row.format.toUpperCase() : '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="时长" align="right">
        <template #default="{ row }">
        {{ formatDuration(row.duration) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="fileId" label="文件ID" width="160" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用">
        <template #default="{ row }">
        <el-switch
          :model-value="row.enabled !== false"
          active-text="启用"
          inactive-text="停用"
          size="small"
          inline-prompt
          @change="(checked: boolean) => emit('toggle', row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="emit('edit', row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-if="row.fileId" key="preview" @click="emit('preview', row)">试听</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="emit('remove', row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" link @click="emit('reload')">重新加载</el-button>
        <el-button v-else-if="hasFilter" link @click="emit('reset')">清空筛选</el-button>
        <el-button v-else type="primary" @click="emit('create')">上传语音</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
</template>

<style scoped lang="less">
@import './voice-shared.less';

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
