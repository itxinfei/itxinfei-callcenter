<script setup lang="ts">
import dayjs from 'dayjs'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import { xfTagType } from '@/consts/status'
import { formatTime } from './flow-shared'
import type { IvrFlowItem } from '@/apis/ivrFlow'

defineProps<{
  isMobile: boolean
  isNarrowTable: boolean
  list: IvrFlowItem[]
  loading: boolean
  pagination: { current: number; pageSize: number; total: number }
  emptyText: string
  loadError: boolean
  hasFilter: boolean
  openEdit: (row: IvrFlowItem) => void
  confirmToggle: (row: IvrFlowItem) => void
  confirmRemove: (row: IvrFlowItem) => void
  fetchList: () => void
  resetQuery: () => void
  openCreate: () => void
  onTableChange: (current?: number, pageSize?: number) => void
}>()
</script>

<template>
      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="routeName" label="路由名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="流程类型" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.process === 1 ? 'blue' : 'purple')">{{ row.process === 1 ? '呼入' : '呼出' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="priority" label="优先级" width="70">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.status ? 'green' : 'default')">{{ row.status ? '启用' : '停用' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="更新时间" width="110">
        <template #default="{ row }">
        <el-tooltip v-if="row.updateTime" :content="formatTime(row.updateTime)">
        <span>{{ dayjs(row.updateTime).format('MM-DD HH:mm') }}</span>
        </el-tooltip>
        <span v-else class="muted">—</span>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'CALL_ROUTER_CONFIG'" @click="openEdit(row)">设计流程</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item
 v-permission="'CALL_ROUTER_SWITCH'"
 key="status"
        @click="confirmToggle(row)"
        >
        {{ row.status ? '停用' : '启用' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'CALL_ROUTER_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="routeCode" label="路由编码" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="routeName" label="路由名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="流程类型" width="100">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.process === 1 ? 'blue' : 'purple')">{{ row.process === 1 ? '呼入' : '呼出' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="配置类型" width="100">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.type === 1 ? 'green' : 'orange')">{{ row.type === 1 ? '主流程' : '子流程' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="priority" label="优先级">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="callingReg" label="主叫正则" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.callingReg || '不限制' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="calledReg" label="被叫正则" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.calledReg || '不限制' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.status ? 'green' : 'default')">{{ row.status ? '启用' : '停用' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="更新时间" width="120">
        <template #default="{ row }">
        <el-tooltip v-if="row.updateTime" :content="formatTime(row.updateTime)">
        <span>{{ dayjs(row.updateTime).format('MM-DD HH:mm') }}</span>
        </el-tooltip>
        <span v-else class="muted">—</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'CALL_ROUTER_CONFIG'" @click="openEdit(row)">设计流程</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item
 v-permission="'CALL_ROUTER_SWITCH'"
 key="status"
        @click="confirmToggle(row)"
        >
        {{ row.status ? '停用' : '启用' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'CALL_ROUTER_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建流程</el-button>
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
@import './flow-shared.less';

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
