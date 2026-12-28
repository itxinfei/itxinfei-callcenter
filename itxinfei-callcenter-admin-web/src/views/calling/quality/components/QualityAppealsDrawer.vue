<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage as message } from 'element-plus'
import {
  QUALITY_APPEAL_STATUS_COLORS,
  QUALITY_APPEAL_STATUS_LABELS,
  pageQualityAppeal,
  type QualityAppeal
} from '@/apis/quality'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'

const props = defineProps<{
  open: boolean
  /** 父页在申诉提交/复核后 +1，抽屉开着就重新拉一遍列表 */
  refreshKey?: number
}>()
const emit = defineEmits<{
  'update:open': [value: boolean]
  /** 点「复核」：交给父页打开复核弹窗 */
  review: [row: QualityAppeal]
}>()

const { isMobile } = useViewport()
const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const loading = ref(false)
const rows = ref<QualityAppeal[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const status = ref<number | undefined>(undefined)

const pagination = computed(() => ({
  current: pageNum.value,
  pageSize: pageSize.value,
  total: total.value
}))

function statusLabel(value?: number) {
  return QUALITY_APPEAL_STATUS_LABELS[Number(value)] ?? '—'
}

function statusColor(value?: number) {
  return QUALITY_APPEAL_STATUS_COLORS[Number(value)] ?? 'default'
}

async function loadAppeals() {
  loading.value = true
  try {
    const res = await pageQualityAppeal({
      status: status.value,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    rows.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    rows.value = []
    total.value = 0
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function onAppealTableChange(current = 1, pageSizeValue = 20) {
  pageNum.value = current ?? 1
  pageSize.value = pageSizeValue ?? 20
  loadAppeals()
}

function onStatusChange() {
  pageNum.value = 1
  loadAppeals()
}

function openReview(row: QualityAppeal) {
  emit('review', row)
}

watch(
  () => props.open,
  (value) => {
    if (!value) return
    loadAppeals()
  },
  { immediate: true }
)

watch(
  () => props.refreshKey,
  () => {
    if (props.open) loadAppeals()
  }
)
</script>

<template>
<el-drawer v-model="visible" title="质检申诉记录" :size="isMobile ? '100%' : 720" placement="right">
  <div class="toolbar toolbar--drawer">
    <el-select
 v-model="status"
 class="xf-w-150"
 clearable
 placeholder="全部状态"
      @change="onStatusChange"
    >
      <el-option :value="1">待处理</el-option>
      <el-option :value="2">已通过</el-option>
      <el-option :value="3">已驳回</el-option>
    </el-select>
    <el-button @click="loadAppeals">
      <Refresh />
      刷新
    </el-button>
  </div>

  <el-table
    :data="rows"
 v-loading="loading"
 row-key="id"
 size="small"
  >
    <el-table-column v-if="!isMobile" prop="phone" label="客户号码" width="120" />
    <el-table-column v-else prop="phone" label="客户号码" width="120" />
    <el-table-column v-if="!isMobile" prop="extension" label="分机" width="80" />
    <el-table-column v-if="!isMobile" label="原总分" width="76">
      <template #default="{ row }">{{ (row as QualityAppeal).originalScore ?? '—' }}</template>
    </el-table-column>
    <el-table-column v-else label="原总分" width="76">
      <template #default="{ row }">{{ (row as QualityAppeal).originalScore ?? '—' }}</template>
    </el-table-column>
    <el-table-column v-if="!isMobile" label="修正分" width="76">
      <template #default="{ row }">{{ (row as QualityAppeal).revisedScore ?? '—' }}</template>
    </el-table-column>
    <el-table-column v-if="!isMobile" label="状态" width="90">
      <template #default="{ row }">
        <el-tag :type="xfTagType(statusColor((row as QualityAppeal).status))">
          {{ statusLabel((row as QualityAppeal).status) }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column v-else label="状态" width="90">
      <template #default="{ row }">
        <el-tag :type="xfTagType(statusColor((row as QualityAppeal).status))">
          {{ statusLabel((row as QualityAppeal).status) }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!isMobile" prop="reason" label="申诉理由" show-overflow-tooltip />
    <el-table-column v-if="!isMobile" prop="reply" label="复核回复" show-overflow-tooltip />
    <el-table-column v-if="!isMobile" prop="reviewer" label="复核人" width="100" />
    <el-table-column v-if="!isMobile" label="操作" width="100">
      <template #default="{ row }">
        <a v-if="(row as QualityAppeal).status === 1" @click="openReview(row as QualityAppeal)">复核</a>
        <span v-else>—</span>
      </template>
    </el-table-column>
    <el-table-column v-else label="操作" width="100">
      <template #default="{ row }">
        <a v-if="(row as QualityAppeal).status === 1" @click="openReview(row as QualityAppeal)">复核</a>
        <span v-else>—</span>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState description="还没有申诉记录" />
    </template>
  </el-table>
  <ListPager
    :page-num="pagination.current"
    :page-size="pagination.pageSize"
    :total="pagination.total"
    @change="onAppealTableChange"
  />
  <div class="setting-hint">一条质检同一时刻最多一条在办申诉；通过后填了修正分会按当前评分规则重算等级。</div>
</el-drawer>
</template>

<style scoped lang="less">
@import './quality-overlay.less';

/* 申诉记录抽屉顶部工具行 */
.toolbar--drawer {
  display: flex;
  gap: var(--xf-gap);
  align-items: center;
  margin-bottom: var(--xf-gap);
}
</style>
