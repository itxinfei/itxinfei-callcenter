<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import { xfTagType } from '@/consts/status'
import { formatListTime } from '@/utils/time'
import type { Id } from '@/apis/types'
import type { KnowledgeRow } from '@/apis/knowledge'
import { searchModeLabel, sourceLabel, thresholdText, triggerLabel } from './knowledge-shared'

defineProps<{
  isMobile: boolean
  isNarrowTable: boolean
  list: KnowledgeRow[]
  loading: boolean
  pagination: { current: number; pageSize: number; total: number }
  emptyText: string
  loadError: boolean
  hasFilter: boolean
  agentName: (agentId?: Id) => string
  openEdit: (row: KnowledgeRow) => void
  toggleEnabled: (row: KnowledgeRow, checked: boolean) => void
  openRetrieve: (row: KnowledgeRow) => void
  confirmRemove: (row: KnowledgeRow) => void
  fetchList: () => void
  resetQuery: () => void
  openCreate: () => void
  onTableChange: (current?: number, pageSize?: number) => void
}>()
</script>

<template>
      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="知识库" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="所属智能体" width="100" show-overflow-tooltip>
        <template #default="{ row }">
        {{ agentName(row.agentId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="触发通道" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.triggerType === 'function' ? 'purple' : 'cyan')">
        {{ triggerLabel(row.triggerType) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="检索" width="70">
        <template #default="{ row }">
        {{ searchModeLabel(row.searchMode) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="64">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="180">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="retrieve" @click="openRetrieve(row)">试搜</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="知识库" width="160" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="所属智能体" width="100" show-overflow-tooltip>
        <template #default="{ row }">
        {{ agentName(row.agentId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="code" label="编码" width="120" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="触发通道" width="96">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.triggerType === 'function' ? 'purple' : 'cyan')">
        {{ triggerLabel(row.triggerType) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="来源" width="84">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.source === 1 ? 'blue' : row.source === 99 ? 'geekblue' : 'default')">
        {{ sourceLabel(row.source) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="检索" width="72">
        <template #default="{ row }">
        {{ searchModeLabel(row.searchMode) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="阈值 / 片段" width="100">
        <template #default="{ row }">
        {{ thresholdText(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用" width="64">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="createTime" label="创建时间" width="160">
        <template #default="{ row }">
        {{ formatListTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="190">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="retrieve" @click="openRetrieve(row)">试搜</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建知识库</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="onTableChange"
      />
</template>

<style scoped lang="less">
@import './knowledge-shared.less';
</style>
