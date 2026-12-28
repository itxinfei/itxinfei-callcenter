<script setup lang="ts">
import type { CallTrunk } from '@/apis/trunk'
import EmptyState from '@/components/EmptyState.vue'

/**
 * 第三屏：线路运行明细表（窄屏折成四列，宽屏出全部列）。
 */
type LineRow = CallTrunk & {
  todayTotal: number
  todayAnswered: number
  todayMissed: number
  todayAvg: number
  todayRate: number | null
}

defineProps<{
  rows: LineRow[]
  narrow: boolean
  trunksOk: boolean
  trunkEnabled: number
  trunkTotal: number
  unrouted: number
  formatRate: (value?: number | null) => string
  formatDuration: (seconds?: number) => string
  trunkTypeLabel: (value?: number) => string
  xfTagType: (color?: string | null) => 'success' | 'warning' | 'danger' | 'primary' | 'info' | undefined
}>()
</script>

<template>
  <section class="xf-card tile">
    <div class="card__head">
      <h3 class="card__title">线路运行</h3>
      <RouterLink to="/calling/trunk" class="card__link">全部线路</RouterLink>
    </div>
    <p class="tile__sub">
      {{ trunksOk ? `启用 ${trunkEnabled} / 共 ${trunkTotal} 条 · 今日呼叫只算落在本线路的通话${unrouted ? `，另有 ${unrouted} 通未走中继` : ''} · 每 15 秒自动刷新` : '线路数据未取到' }}
    </p>
    <el-table :data="rows" row-key="id" size="small" :max-height="rows.length > 7 ? 280 : undefined">
      <el-table-column v-if="narrow" prop="name" label="线路" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="narrow" label="今日呼叫" width="76">
        <template #default="{ row }">
          {{ row.todayTotal }}
        </template>
      </el-table-column>
      <el-table-column v-if="narrow" label="接通率" width="72">
        <template #default="{ row }">
          {{ formatRate(row.todayRate) }}
        </template>
      </el-table-column>
      <el-table-column v-if="narrow" label="状态" width="64">
        <template #default="{ row }">
          <el-tag :type="xfTagType(row.enabled ? 'green' : 'default')">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" prop="name" label="线路" width="190" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="类型" width="80">
        <template #default="{ row }">
          {{ trunkTypeLabel(row.trunkType) }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="今日呼叫" width="90" align="right">
        <template #default="{ row }">
          {{ row.todayTotal }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="接通" width="80" align="right">
        <template #default="{ row }">
          {{ row.todayAnswered }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="未接" width="80" align="right">
        <template #default="{ row }">
          {{ row.todayMissed }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="均长" width="84" align="right">
        <template #default="{ row }">
          {{ row.todayAvg ? formatDuration(row.todayAvg) : '—' }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(narrow)" label="接通率" width="90" align="right">
        <template #default="{ row }">
          {{ formatRate(row.todayRate) }}
        </template>
      </el-table-column>
      <el-table-column v-else label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="xfTagType(row.enabled ? 'green' : 'default')">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <template #empty>
        <EmptyState compact :description="trunksOk ? '还没有配置线路' : '线路数据暂时取不到，稍后自动重试'" />
      </template>
    </el-table>
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';
</style>
