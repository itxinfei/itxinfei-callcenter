<script setup lang="ts">
import type { PlatformTenant } from '@/apis/platform'

/**
 * 第五屏：租户用量（平台视角，仅在有租户数据时由页面渲染）。
 */
defineProps<{
  rows: PlatformTenant[]
  narrow: boolean
  tenantTotal: number
  tenantEnabled: number
  xfTagType: (color?: string | null) => 'success' | 'warning' | 'danger' | 'primary' | 'info' | undefined
}>()
</script>

<template>
  <section class="xf-card tile">
    <div class="card__head">
      <h3 class="card__title">租户用量</h3>
      <span class="card__meta">共 {{ tenantTotal }} 个租户 · 启用 {{ tenantEnabled }} 个</span>
    </div>
    <el-table :data="rows" row-key="tenantCode" size="small" max-height="240">
      <el-table-column v-if="narrow" prop="tenantName" label="租户" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="narrow" label="状态" width="64">
        <template #default="{ row }">
          <el-tag :type="xfTagType(row.enabled ? 'green' : 'default')">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="narrow" label="坐席" width="64">
        <template #default="{ row, column }">
          {{ row[column.key] ?? '—' }}
        </template>
      </el-table-column>
      <el-table-column v-if="narrow" label="线路" width="64">
        <template #default="{ row, column }">
          {{ row[column.key] ?? '—' }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" prop="tenantName" label="租户" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="!(narrow)" prop="tenantCode" label="编码" width="110">
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="状态" width="88">
        <template #default="{ row }">
          <el-tag :type="xfTagType(row.enabled ? 'green' : 'default')">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="坐席" width="80" align="right">
        <template #default="{ row, column }">
          {{ row[column.key] ?? '—' }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="线路" width="80" align="right">
        <template #default="{ row, column }">
          {{ row[column.key] ?? '—' }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="DID" width="80" align="right">
        <template #default="{ row, column }">
          {{ row[column.key] ?? '—' }}
        </template>
      </el-table-column>
      <el-table-column v-if="narrow" label="账号额度" width="100" align="right">
        <template #default="{ row }">
          {{ row.accountNumber === -1 ? '不限' : row.accountNumber ?? '—' }}
        </template>
      </el-table-column>
    </el-table>
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';
</style>
