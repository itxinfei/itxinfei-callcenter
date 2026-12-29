<script setup lang="ts">
import type { CallModel } from '@/apis/model'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'

defineProps<{
  isMobile: boolean
  list: CallModel[]
  loading: boolean
  verifyingId: Id | null
  emptyText: string
  loadError: boolean
  hasFilter: boolean
  providerLabel: (value?: string) => string
  protocolLabel: (value?: string) => string
  typeLabel: (value?: number | string) => string
  hasPrice: (record: CallModel) => boolean
  priceText: (value?: number | null) => string
  verify: (row: CallModel) => void
  openEdit: (row: CallModel) => void
  confirmRemove: (row: CallModel) => void
  fetchList: () => void
  resetQuery: () => void
  openCreate: () => void
}>()

/** 1200 以下内容区不到 960：收掉「模型地址/创建人/创建时间」，模型地址编辑弹窗里有 */
const { isMobile: isNarrowTable } = useViewport(1200)
</script>

<template>
      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="模型名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="厂商" width="100">
        <template #default="{ row }">
        {{ providerLabel(row.provider) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="接入协议" width="100">
        <template #default="{ row }">
        <el-tag :type="xfTagType('blue')">{{ protocolLabel(row.protocol) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="类型" width="80">
        <template #default="{ row }">
        <el-tag>{{ typeLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="单价" width="100" align="right">
        <template #default="{ row }">
        <template v-if="hasPrice(row)">
        <span class="price-text">入 {{ priceText(row.promptPricePer1k) }} / 出 {{ priceText(row.completionPricePer1k) }}</span>
        </template>
        <span v-else class="price-empty">未配置</span>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="140">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="verify(row)">{{ verifyingId === row.id ? '检测中' : '检测' }}</a>
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="模型名称" width="160" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="厂商" width="68">
        <template #default="{ row }">
        {{ providerLabel(row.provider) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="接入协议" width="88">
        <template #default="{ row }">
        <el-tag :type="xfTagType('blue')">{{ protocolLabel(row.protocol) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="类型" width="84">
        <template #default="{ row }">
        <el-tag>{{ typeLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="model" label="模型标识" width="190" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="单价" width="158" align="right">
        <template #default="{ row }">
        <template v-if="hasPrice(row)">
        <span class="price-text">入 {{ priceText(row.promptPricePer1k) }} / 出 {{ priceText(row.completionPricePer1k) }}</span>
        </template>
        <span v-else class="price-empty">未配置</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="verify(row)">{{ verifyingId === row.id ? '检测中' : '检测' }}</a>
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建模型</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
</template>

<style scoped lang="less">
@import './model-shared.less';

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.price-text {
  color: var(--xf-text-2);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.price-empty {
  color: var(--xf-text-3);
}
</style>
