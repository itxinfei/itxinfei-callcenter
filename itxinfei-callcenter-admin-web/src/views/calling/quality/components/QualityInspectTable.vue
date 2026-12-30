<script setup lang="ts">
import type { QualityInspect } from '@/apis/quality'
import EmptyState from '@/components/EmptyState.vue'
import QualityLevelTag from './QualityLevelTag.vue'
import QualitySourceTag from './QualitySourceTag.vue'
import { formatTime } from './quality-shared'

defineProps<{
  list: QualityInspect[]
  loading: boolean
  /** 1400 以下走六列精简版（原 index.vue 口径：十列固定宽合计 1112，视口要 1384 以上） */
  isNarrowTable: boolean
  emptyText: string
  loadError: boolean
  hasFilter: boolean
}>()

const emit = defineEmits<{
  edit: [row: QualityInspect]
  appeal: [row: QualityInspect]
  remove: [row: QualityInspect]
  reload: []
  reset: []
  create: []
}>()
</script>

<template>
  <el-table :data="list" v-loading="loading" row-key="id" size="small">
    <el-table-column v-if="isNarrowTable" prop="phone" label="客户号码" width="120">
    </el-table-column>
    <el-table-column v-if="isNarrowTable" prop="extension" label="分机" width="70">
      <template #default="{ row }">
        {{ row.extension || '—' }}
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="总分" width="64">
      <template #default="{ row }">
        <b>{{ row.totalScore ?? '—' }}</b>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="等级" width="84">
      <template #default="{ row }">
        <QualityLevelTag :level="row.level" />
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" prop="inspector" label="质检人" width="84">
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="操作" width="150">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('edit', row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="appeal" @click="emit('appeal', row)">申诉</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a class="danger-link" @click="emit('remove', row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="callId" label="通话ID" width="150" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="phone" label="客户号码" width="120">
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="extension" label="分机" width="70">
      <template #default="{ row }">
        {{ row.extension || '—' }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="通话时间" width="150">
      <template #default="{ row }">
        {{ formatTime(row.callTime) }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="总分" width="64">
      <template #default="{ row }">
        <b>{{ row.totalScore ?? '—' }}</b>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="等级" width="84">
      <template #default="{ row }">
        <QualityLevelTag :level="row.level" />
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="来源" width="80">
      <template #default="{ row }">
        <QualitySourceTag :source="row.source" />
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="inspector" label="质检人" width="84">
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="质检时间" width="150">
      <template #default="{ row }">
        {{ formatTime(row.createTime) }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="操作" width="160">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('edit', row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="appeal" @click="emit('appeal', row)">申诉</el-dropdown-item>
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
          <el-button v-else type="primary" @click="emit('create')">新建质检</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>
</template>

<style scoped lang="less">
@import './quality-list.less';
</style>
