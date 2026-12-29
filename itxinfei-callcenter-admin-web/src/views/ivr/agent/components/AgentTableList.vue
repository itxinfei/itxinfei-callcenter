<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import { xfTagType } from '@/consts/status'
import type { AgentRow } from '@/apis/agent'

defineProps<{
  isMobile: boolean
  isNarrowTable: boolean
  list: AgentRow[]
  loading: boolean
  pagination: { current: number; pageSize: number; total: number }
  emptyText: string
  loadError: boolean
  hasFilter: boolean
  openEdit: (row: AgentRow) => void
  openDetail: (row: AgentRow) => void
  confirmToggleStatus: (row: AgentRow) => void
  confirmRemove: (row: AgentRow) => void
  fetchList: () => void
  resetQuery: () => void
  openCreate: () => void
  onTableChange: (current?: number, pageSize?: number) => void
}>()
</script>

<template>
      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="智能体名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="provider" label="厂商" width="90">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.status ? 'green' : 'default')">
        {{ row.status ? '启用' : '停用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="createTime" label="创建时间" width="120">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="190">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a @click="openDetail(row)">配置</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="status" @click="confirmToggleStatus(row)">
        {{ row.status ? '停用' : '启用' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="智能体名称" width="140" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="provider" label="厂商" width="100">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="model" label="模型" width="210" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.model || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="voice" label="音色" width="100">
        <template #default="{ row }">
        {{ row.voice || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.status ? 'green' : 'default')">
        {{ row.status ? '启用' : '停用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="createTime" label="创建时间" width="150">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="200">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a @click="openDetail(row)">配置</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="status" @click="confirmToggleStatus(row)">
        {{ row.status ? '停用' : '启用' }}
        </el-dropdown-item>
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
        <el-button v-else type="primary" @click="openCreate">新建智能体</el-button>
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
@import './agent-shared.less';
</style>
