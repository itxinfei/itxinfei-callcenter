<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import dayjs, { type Dayjs } from 'dayjs'
import { message } from 'ant-design-vue'
import { DownloadOutlined, FilterOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import {
  CALL_TYPE_OPTIONS,
  getCdrAiShare,
  reportCdr,
  type CdrAiShare,
  type CdrDimensionStat,
  type CdrQuery
} from '@/apis/cdr'
import { getErrorMessage } from '@/utils/error'
import BarMeter from '@/components/BarMeter.vue'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'

type Dimension = 'seat' | 'line' | 'queue'

const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出报表 */
const filtersOpen = ref(false)
const dimension = ref<Dimension>('seat')
const loading = ref(false)
/** 接口失败不当作「没有数据」 */
const loadError = ref(false)
const rows = ref<CdrDimensionStat[]>([])
const share = ref<CdrAiShare | null>(null)
const shareLoading = ref(false)
const shareError = ref('')
const range = ref<[Dayjs, Dayjs]>([dayjs().startOf('day'), dayjs().endOf('day')])
const query = reactive({
  type: undefined as number | undefined,
  phone: ''
})

const DIMENSION_LABELS: Record<Dimension, string> = {
  seat: '坐席/分机',
  line: '线路',
  queue: '转接队列'
}

const dimensionLabel = computed(() => DIMENSION_LABELS[dimension.value])

/** 十列固定宽合计 1045，视口要 ≥1384 才放得下（1280 内容区只有 1008 会溢 87），故断点取 1400 */
const { isMobile: isNarrowTable } = useViewport(1400)

const columns = computed(() => {
  if (isNarrowTable.value) {
    return [
      { title: dimensionLabel.value, dataIndex: 'key', width: 130, ellipsis: true },
      { title: '通话总量', dataIndex: 'total', width: 90, align: 'right' },
      { title: '已接听', dataIndex: 'answered', width: 85, align: 'right' },
      { title: '未接听', dataIndex: 'missed', width: 85, align: 'right' },
      { title: '呼入', dataIndex: 'inbound', width: 80, align: 'right' },
      { title: '呼出', dataIndex: 'outbound', width: 80, align: 'right' },
      { title: '接通率', key: 'answerRate', width: 90, align: 'right' }
    ]
  }
  return [
    { title: dimensionLabel.value, dataIndex: 'key', width: 150, ellipsis: true },
    { title: '通话总量', dataIndex: 'total', width: 105, align: 'right' },
    { title: '已接听', dataIndex: 'answered', width: 95, align: 'right' },
    { title: '未接听', dataIndex: 'missed', width: 95, align: 'right' },
    { title: '呼入', dataIndex: 'inbound', width: 90, align: 'right' },
    { title: '呼出', dataIndex: 'outbound', width: 90, align: 'right' },
    { title: '转人工', dataIndex: 'transferred', width: 90, align: 'right' },
    { title: '接通率', key: 'answerRate', width: 105, align: 'right' },
    { title: '通话总时长', key: 'talkSeconds', width: 120, align: 'right' },
    { title: '平均时长', key: 'avgSeconds', width: 105, align: 'right' }
  ]
})

const summary = computed(() => {
  const total = rows.value.reduce((sum, row) => sum + (row.total || 0), 0)
  const answered = rows.value.reduce((sum, row) => sum + (row.answered || 0), 0)
  const talk = rows.value.reduce((sum, row) => sum + (row.talkSeconds || 0), 0)
  return {
    dimensions: rows.value.length,
    total,
    answered,
    answerRate: total > 0 ? (answered / total) * 100 : 0,
    avgSeconds: answered > 0 ? Math.round(talk / answered) : 0
  }
})

function buildParams(): CdrQuery {
  const params: CdrQuery = {
    beginTime: range.value?.[0]?.format('YYYY-MM-DD HH:mm:ss'),
    endTime: range.value?.[1]?.format('YYYY-MM-DD HH:mm:ss')
  }
  if (query.type !== undefined) params.type = query.type
  const phone = query.phone.trim()
  if (phone) params.phone = phone
  return params
}

async function fetchReport() {
  loading.value = true
  loadError.value = false
  // 占比与主表同区间，但不互相阻塞：占比失败不影响维度报表展示
  fetchShare()
  try {
    const res = await reportCdr(dimension.value, buildParams())
    rows.value = res.data ?? []
  } catch (e) {
    rows.value = []
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

async function fetchShare() {
  shareLoading.value = true
  shareError.value = ''
  try {
    const res = await getCdrAiShare({
      begin: range.value?.[0]?.format('YYYY-MM-DD'),
      end: range.value?.[1]?.format('YYYY-MM-DD')
    })
    share.value = res.data ?? null
  } catch (e) {
    share.value = null
    shareError.value = getErrorMessage(e)
  } finally {
    shareLoading.value = false
  }
}

function retryShare() {
  fetchShare()
}

/** 三桶固定顺序，颜色由 BarMeter tone 承担，页面不写色值 */
const shareRows = computed(() => {
  if (!share.value) return []
  return [
    { key: 'ai', label: 'AI 独立完成', calls: share.value.aiCalls, rate: share.value.aiRate, tone: 'success' as const },
    { key: 'transfer', label: '转人工', calls: share.value.transferCalls, rate: share.value.transferRate, tone: 'warn' as const },
    { key: 'other', label: '其他人工处理', calls: share.value.otherCalls, rate: share.value.otherRate, tone: 'muted' as const }
  ]
})

function switchDimension(value: Dimension) {
  dimension.value = value
  fetchReport()
}

function onDimensionChange(event: { target: { value: unknown } }) {
  switchDimension(event.target.value as Dimension)
}

function resetQuery() {
  query.type = undefined
  query.phone = ''
  range.value = [dayjs().startOf('day'), dayjs().endOf('day')]
  fetchReport()
}

function formatSeconds(value?: number) {
  const seconds = Math.max(0, value ?? 0)
  if (seconds < 60) return `${seconds} 秒`
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes} 分 ${seconds % 60} 秒`
  return `${Math.floor(minutes / 60)} 时 ${minutes % 60} 分`
}

function rateText(value?: number) {
  return `${(value ?? 0).toFixed(2)}%`
}

const hasFilter = computed(() => query.type !== undefined || Boolean(query.phone.trim()))

const emptyText = computed(() =>
  loadError.value
    ? '报表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有报表数据，换个条件再试'
      : '该时间段没有通话数据'
)

/** 接通率分档：颜色走语义 class，不在模板里拼 hex */
function rateTone(value?: number) {
  const rate = value ?? 0
  if (rate >= 80) return 'xf-tone-good'
  if (rate >= 50) return 'xf-tone-warn'
  return 'xf-tone-bad'
}

/** 报表是聚合结果，行数有限，直接在前端拼 CSV，不再多开后端接口 */
function exportReport() {
  if (!rows.value.length) {
    message.warning('当前没有可导出的数据')
    return
  }
  const header = [dimensionLabel.value, '通话总量', '已接听', '未接听', '呼入', '呼出', '转人工', '接通率(%)', '通话总时长(秒)', '平均时长(秒)']
  const lines = [header.join(',')]
  for (const row of rows.value) {
    lines.push([
      `"${(row.key || '').replace(/"/g, '""')}"`,
      row.total ?? 0,
      row.answered ?? 0,
      row.missed ?? 0,
      row.inbound ?? 0,
      row.outbound ?? 0,
      row.transferred ?? 0,
      (row.answerRate ?? 0).toFixed(2),
      row.talkSeconds ?? 0,
      row.avgSeconds ?? 0
    ].join(','))
  }
  const blob = new Blob(['\uFEFF' + lines.join('\r\n')], { type: 'text/csv;charset=UTF-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `通话报表_${DIMENSION_LABELS[dimension.value].replace('/', '')}_${dayjs().format('yyyyMMddHHmm')}.csv`
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

onMounted(fetchReport)
</script>

<template>
  <div class="xf-page">
    <div class="stats-grid">
      <div class="xf-card stat-card">
        <div class="stat-card__label">覆盖{{ dimensionLabel }}</div>
        <div class="stat-card__value">{{ summary.dimensions }}<span>个</span></div>
        <div class="stat-card__foot">当前筛选范围内有通话的维度</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">通话总量</div>
        <div class="stat-card__value">{{ summary.total }}</div>
        <div class="stat-card__foot">已接听 {{ summary.answered }} 通</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">接通率</div>
        <div class="stat-card__value">{{ summary.answerRate.toFixed(2) }}<span>%</span></div>
        <div class="stat-card__foot">已接听 / 通话总量</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">平均通话时长</div>
        <div class="stat-card__value">{{ formatSeconds(summary.avgSeconds) }}</div>
        <div class="stat-card__foot">按已接听通话计算</div>
      </div>
    </div>

    <div class="xf-card xf-card--solid share-card">
      <div class="share-card__head">
        <span class="share-card__title">AI 与人工服务占比</span>
        <span v-if="share" class="share-card__range">
          {{ share.begin }} ~ {{ share.end }} · 已接听 {{ share.answeredCalls }} 通
        </span>
      </div>
      <a-spin v-if="shareLoading" />
      <EmptyState v-else-if="shareError" compact :description="`占比暂时取不到：${shareError}`">
        <template #action>
          <a-button size="small" @click="retryShare">重新加载</a-button>
        </template>
      </EmptyState>
      <div v-else-if="share && share.answeredCalls > 0" class="share-list">
        <div v-for="item in shareRows" :key="item.key" class="share-row">
          <div class="share-row__meta">
            <span class="share-row__label">{{ item.label }}</span>
            <b class="share-row__value">{{ item.rate.toFixed(2) }}<span>%</span></b>
          </div>
          <BarMeter :value="item.calls" :max="share.answeredCalls" :tone="item.tone" />
          <div class="share-row__calls">{{ item.calls }} 通</div>
        </div>
        <p class="share-card__foot">
          口径：以已接听通话为分母。呼入接通即视为 AI 服务；AI 独立完成指未转人工的呼入通话，转人工含转接尝试，差额归入其他人工处理（含呼出与内部通话）。
        </p>
      </div>
      <EmptyState v-else compact description="该时间段没有已接听的通话数据" />
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <FilterOutlined />
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">维度</span>
            <a-radio-group :value="dimension" button-style="solid" @change="onDimensionChange">
              <a-radio-button value="seat">按坐席</a-radio-button>
              <a-radio-button value="line">按线路</a-radio-button>
              <a-radio-button value="queue">按队列</a-radio-button>
            </a-radio-group>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">呼叫类型</span>
            <a-select
              v-model:value="query.type"
              allow-clear
              placeholder="全部"
              class="xf-w-130"
              :options="CALL_TYPE_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">号码</span>
            <a-input v-model:value="query.phone" allow-clear placeholder="支持模糊" class="xf-w-170" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">统计时间</span>
            <a-range-picker
              v-model:value="range"
              :show-time="!isMobile"
              :format="isMobile ? 'MM-DD HH:mm' : 'YYYY-MM-DD HH:mm:ss'"
              class="xf-w-range"
              :allow-clear="false"
            />
          </div>
        </template>
        <div class="toolbar__actions">
          <a-button type="primary" @click="fetchReport">
            <SearchOutlined />
            查询
          </a-button>
          <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
            <ReloadOutlined />
            重置
          </a-button>
          <a-button @click="exportReport">
            <DownloadOutlined />
            {{ isMobile ? '导出' : '导出本页' }}
          </a-button>
        </div>
      </div>

      <a-alert
        type="info"
        show-icon
        message="报表按当前筛选条件实时聚合通话记录：坐席维度取每条通话最后处理的分机，线路维度取通话实际使用的线路，队列维度按转人工记录里的目标队列统计——一次转接算一行，多转接的通话会在多个队列各计一次。未进队列的通话（纯 AI 服务、直接分机）不计入队列维度。"
        class="xf-mb-md"
      />

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        row-key="key"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'answerRate'">
            <span class="report__rate" :class="rateTone(record.answerRate)">{{ rateText(record.answerRate) }}</span>
          </template>
          <template v-else-if="column.key === 'talkSeconds'">
            {{ formatSeconds(record.talkSeconds) }}
          </template>
          <template v-else-if="column.key === 'avgSeconds'">
            {{ formatSeconds(record.avgSeconds) }}
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchReport">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <MobileCardList v-else :items="rows" :loading="loading" :empty-description="emptyText">
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div class="xf-mcard__title">{{ item.key || '(未分配)' }}</div>
            <div class="xf-mcard__sub" :class="rateTone(item.answerRate)">
              接通 {{ rateText(item.answerRate) }}
            </div>
          </div>
          <div class="xf-mcard__rows">
            <div class="xf-mcard__row"><span>通话总量</span><b>{{ item.total }}</b></div>
            <div class="xf-mcard__row"><span>已接听 / 未接听</span><b>{{ item.answered }} / {{ item.missed }}</b></div>
            <div class="xf-mcard__row"><span>呼入 / 呼出</span><b>{{ item.inbound }} / {{ item.outbound }}</b></div>
            <div class="xf-mcard__row"><span>转人工</span><b>{{ item.transferred }}</b></div>
            <div class="xf-mcard__row"><span>通话总时长</span><b>{{ formatSeconds(item.talkSeconds) }}</b></div>
            <div class="xf-mcard__row"><span>平均时长</span><b>{{ formatSeconds(item.avgSeconds) }}</b></div>
          </div>
        </template>
      </MobileCardList>
    </div>
  </div>
</template>

<style scoped lang="less">
.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--xf-gap);
  }
}

.stat-card {
  padding: var(--xf-gap-md) var(--xf-gap-md);
}

.stat-card__label {
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.stat-card__value {
  margin: var(--xf-gap-xs) 0 var(--xf-gap-2xs);
  font-size: var(--xf-font-xl);
  font-weight: 600;
  line-height: 1.2;
}

.stat-card__value span {
  margin-left: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
  font-weight: 400;
  color: var(--xf-text-2);
}

.stat-card__foot {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.report__rate {
  font-weight: 600;
}

.share-card {
  margin-bottom: var(--xf-gap-md);
}

.share-card__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap);
  flex-wrap: wrap;
  margin-bottom: var(--xf-gap-md);
}

.share-card__title {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.share-card__range {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.share-list {
  display: grid;
  gap: var(--xf-gap);
}

.share-row {
  display: grid;
  gap: var(--xf-gap-2xs);
}

.share-row__meta {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap);
}

.share-row__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.share-row__value {
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
}

.share-row__value span {
  margin-left: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  font-weight: 400;
  color: var(--xf-text-3);
}

.share-row__calls {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.share-card__foot {
  margin: var(--xf-gap) 0 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}
</style>
