<script setup lang="ts">
import { Phone } from '@element-plus/icons-vue'
import type { LineNumberInfo } from '@/apis/lineProvider'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'

defineProps<{
  numbers: LineNumberInfo[]
  loading: boolean
}>()

const emit = defineEmits<{
  (e: 'reserve'): void
  (e: 'confirm', record: LineNumberInfo, mode: 'reserve' | 'release'): void
}>()

/** 供应商侧返回的是号码平台的状态码，列表里统一成中文 + 语义色，别把 AVAILABLE 直接丢给用户 */
const NUMBER_STATUS: Record<string, { label: string; color: string }> = {
  AVAILABLE: { label: '可用', color: 'success' },
  RESERVED: { label: '已预留', color: 'warning' },
  IN_USE: { label: '使用中', color: 'blue' },
  RELEASED: { label: '已释放', color: '' },
  DISABLED: { label: '已停用', color: '' }
}

function statusLabel(status?: string) {
  if (!status) return '未知'
  return NUMBER_STATUS[status.toUpperCase()]?.label ?? status
}

function statusColor(status?: string) {
  return NUMBER_STATUS[status?.toUpperCase() ?? '']?.color ?? ''
}

/**
 * 动作按状态给，不按「有就全都给」：
 *   可用 AVAILABLE → 只给「预留」
 *   已预留 RESERVED → 只给「释放」
 *   使用中 IN_USE → 给「释放」，但点下去先提示解除本地 DID/路由引用（父页确认框里说明）
 *   已释放/已停用 → 不给动作，避免点了才报错
 */
function canReserve(status?: string) {
  return status?.toUpperCase() === 'AVAILABLE'
}

function canRelease(status?: string) {
  const normalized = status?.toUpperCase()
  return normalized === 'RESERVED' || normalized === 'IN_USE'
}

/** 月租后端按分存储，列表按元展示 */
function feeYuan(fen?: number) {
  return `¥${((fen ?? 0) / 100).toFixed(2)}`
}

const { isMobile } = useViewport()
/** 窄屏：目录列合并，避免 1280 以下挤爆 */
const { isMobile: isNarrow } = useViewport(1200)
</script>

<template>
  <div class="xf-card xf-card--solid">
    <div class="toolbar toolbar--between">
      <h3 class="block-title">号码资源</h3>
      <el-button size="small" @click="emit('reserve')">
        <Phone />
        预留号码
      </el-button>
    </div>
    <el-table v-if="!isMobile" :data="numbers" v-loading="loading" row-key="number" size="small"
        :class="isNarrow ? 'xf-table-scroll xf-table-scroll--x420' : 'xf-table-scroll xf-table-scroll--x940'">
      <el-table-column v-if="isNarrow" prop="number" label="号码" width="150" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="isNarrow" prop="status" label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="xfTagType(statusColor(row.status))">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="isNarrow" label="操作" width="120">
      <template #default="{ row }">
      <el-button v-if="canReserve(row.status)" size="small" link @click="emit('confirm', row as LineNumberInfo, 'reserve')">预留</el-button>
      <el-button v-if="canRelease(row.status)" size="small" link @click="emit('confirm', row as LineNumberInfo, 'release')">释放</el-button>
      <span v-if="!canReserve(row.status) && !canRelease(row.status)" class="muted">—</span>
      </template>
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" prop="number" label="号码" width="170">
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" prop="providerRef" label="供应商引用" width="180" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="xfTagType(statusColor(row.status))">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" prop="numberType" label="类型" width="100">
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" prop="region" label="地区" width="110">
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" prop="monthlyFeeFen" label="月租" width="100">
        <template #default="{ row }">
          {{ feeYuan(row.monthlyFeeFen) }}
        </template>
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" label="操作" width="150">
      <template #default="{ row }">
      <el-button v-if="canReserve(row.status)" size="small" link @click="emit('confirm', row as LineNumberInfo, 'reserve')">预留</el-button>
      <el-button v-if="canRelease(row.status)" size="small" link @click="emit('confirm', row as LineNumberInfo, 'release')">释放</el-button>
      <span v-if="!canReserve(row.status) && !canRelease(row.status)" class="muted">—</span>
      </template>
      </el-table-column>
      <template #empty>
      <EmptyState description="供应商侧暂无可开号码" />
      </template>
    </el-table>
    <MobileCardList
      v-else
      :items="numbers"
      :loading="loading"
      empty-description="供应商侧暂无可开号码"
    >
      <template #item="{ item }">
        <div class="xf-mcard__head">
          <div>
            <div class="xf-mcard__title">{{ item.number }}</div>
            <div class="xf-mcard__sub">{{ item.providerRef || '—' }}</div>
          </div>
          <el-tag :type="xfTagType(statusColor(item.status))">{{ statusLabel(item.status) }}</el-tag>
        </div>
        <div class="xf-mcard__rows">
          <div class="xf-mcard__row">
            <label>类型</label>
            <span>{{ item.numberType || '—' }}</span>
          </div>
          <div class="xf-mcard__row">
            <label>地区</label>
            <span>{{ item.region || '—' }}</span>
          </div>
          <div class="xf-mcard__row">
            <label>月租</label>
            <span>{{ feeYuan(item.monthlyFeeFen) }}</span>
          </div>
        </div>
        <div class="xf-mcard__actions">
          <a v-if="canReserve(item.status)" @click="emit('confirm', item, 'reserve')">预留</a>
          <a v-if="canRelease(item.status)" class="danger" @click="emit('confirm', item, 'release')">释放</a>
          <span v-if="!canReserve(item.status) && !canRelease(item.status)" class="disabled">无可用操作</span>
        </div>
      </template>
    </MobileCardList>
  </div>
</template>

<style scoped lang="less">
@import './line-provider-shared.less';
</style>
