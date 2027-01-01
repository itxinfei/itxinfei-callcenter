<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  exportCdrCsv,
  getCdrDetail,
  getCdrRecording,
  downloadCdrRecording,
  getCdrStats,
  getCdrTranscripts,
  getCdrTurns,
  pageCdrRecords,
  retryCdrTranscript,
  type CdrDetail,
  type CdrQuery,
  type CdrRecord,
  type CdrRecording,
  type CdrStats,
  type CdrTranscript,
  type CdrTurn
} from '@/apis/cdr'
import { getErrorMessage } from '@/utils/error'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import CdrStatsPanel from './components/CdrStatsPanel.vue'
import CdrFilterBar from './components/CdrFilterBar.vue'
import CdrRecordTable from './components/CdrRecordTable.vue'
import CdrMobileCardList from './components/CdrMobileCardList.vue'
import CdrDetailDrawer from './components/CdrDetailDrawer.vue'

const today = dayjs()
/** Element Plus 日期组件绑的是字符串，提交口径与原 dayjs.format() 输出保持一致 */
const DATETIME_TEXT = 'YYYY-MM-DD HH:mm:ss'
const DATE_TEXT = 'YYYY-MM-DD'
const { isMobile } = useViewport()
const statsDate = ref<string>(today.format(DATE_TEXT))
const stats = ref<CdrStats | null>(null)
const statsLoading = ref(false)
const range = ref<[string, string]>([today.startOf('day').format(DATETIME_TEXT), today.endOf('day').format(DATETIME_TEXT)])

const loading = ref(false)
/** 接口挂了和"库里没话单"要分开：前者别劝用户去打测试电话 */
const loadError = ref(false)
const showMore = ref(false)
/* 手机端筛选默认收起，只留「筛选 / 查询」，避免首屏被表单占满 */
const filtersOpen = ref(false)
const list = ref<CdrRecord[]>([])
const total = ref(0)
const query = reactive({
  phone: '',
  type: undefined as number | undefined,
  state: undefined as number | undefined,
  hangupState: undefined as number | undefined,
  isTransfer: undefined as boolean | undefined,
  hasRepeat: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

function buildParams() {
  return {
    ...query,
    beginTime: range.value?.[0] ?? '',
    endTime: range.value?.[1] ?? ''
  }
}

/** 是否真带了筛选条件（日期范围默认今天，不算） */
const hasFilter = computed(() =>
  Boolean(
    query.phone ||
      query.type !== undefined ||
      query.state !== undefined ||
      query.hangupState !== undefined ||
      query.isTransfer !== undefined ||
      query.hasRepeat !== undefined
  )
)

const emptyText = computed(() =>
  loadError.value
    ? '话单暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有通话记录，换个条件或放宽时间再试'
      : '还没有通话记录，打一通电话就会留一条'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageCdrRecords(buildParams())
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

async function fetchStats() {
  statsLoading.value = true
  try {
    const res = await getCdrStats(statsDate.value || '')
    stats.value = res.data ?? null
  } catch (e) {
    stats.value = null
    message.error(getErrorMessage(e))
  } finally {
    statsLoading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.phone = ''
  query.type = undefined
  query.state = undefined
  query.hangupState = undefined
  query.isTransfer = undefined
  query.hasRepeat = undefined
  query.pageNum = 1
  query.pageSize = 20
  range.value = [dayjs().startOf('day').format(DATETIME_TEXT), dayjs().endOf('day').format(DATETIME_TEXT)]
  fetchList()
}

function onTableChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

const exporting = ref(false)
/** 勾选后才导出完整号码：默认脱敏；导出前弹风险确认，后端同时记审计日志 */
const exportPlain = ref(false)
async function exportCsv() {
  const params = buildParams() as CdrQuery
  if (exportPlain.value) {
    try {
      await confirmAction({
        title: '确认导出完整号码？',
        content:
          '本次导出的 CSV 将包含未脱敏的完整手机号，存在泄露风险；请确认已获授权并妥善保管文件。',
        okText: '继续导出'
      })
    } catch {
      return
    }
    params.mask = false
  }
  exporting.value = true
  try {
    await exportCdrCsv(params)
    message.success('已开始下载导出文件')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    exporting.value = false
  }
}

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<CdrDetail | null>(null)
const recording = ref<CdrRecording | null>(null)
const detailId = ref('')
const turns = ref<CdrTurn[]>([])
const turnsLoading = ref(false)
const turnsError = ref(false)
const transcripts = ref<CdrTranscript[]>([])
const transcriptLoading = ref(false)
const transcriptError = ref(false)
const transcriptRetrying = ref(false)
/** 默认折叠的转写条目 id；点「展开」后移除，长文本不止一屏时用 */
const transcriptExpanded = ref<Set<string>>(new Set())

async function openDetail(record: CdrRecord) {
  if (!record.id) return
  detailId.value = record.id
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  recording.value = null
  transcriptExpanded.value = new Set()
  // 轮次与转写各自单独拉：取不到不应阻断详情主体
  loadTurns(record.id)
  loadTranscripts(record.id)
  try {
    const [detailRes, recordingRes] = await Promise.all([
      getCdrDetail(record.id),
      getCdrRecording(record.id)
    ])
    detail.value = detailRes.data ?? null
    recording.value = recordingRes.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    detailLoading.value = false
  }
}

/** 轮次级留档：第几句、模型整段应答、是否被打断；失败时区块内给重试 */
async function loadTurns(id: string) {
  turnsLoading.value = true
  turnsError.value = false
  try {
    const res = await getCdrTurns(id)
    turns.value = res.data ?? []
  } catch (e) {
    turnsError.value = true
    turns.value = []
  } finally {
    turnsLoading.value = false
  }
}

function retryTurns() {
  if (detailId.value) loadTurns(detailId.value)
}

/** 录音转写：人工坐席通话的 ASR 全文，一段录音一条；失败时区块内给重试 */
async function loadTranscripts(id: string) {
  transcriptLoading.value = true
  transcriptError.value = false
  try {
    const res = await getCdrTranscripts(id)
    transcripts.value = res.data ?? []
  } catch (e) {
    transcriptError.value = true
    transcripts.value = []
  } finally {
    transcriptLoading.value = false
  }
}

/** 手动补一次转写：后端对未成功的段执行 ASR，成功与否都刷新列表看最新状态 */
async function retryTranscripts() {
  if (!detailId.value || transcriptRetrying.value) return
  transcriptRetrying.value = true
  try {
    const res = await retryCdrTranscript(detailId.value)
    if (res.data) {
      message.success('录音转写已完成')
    } else {
      message.warning('没有可重试的转写记录')
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    transcriptRetrying.value = false
    if (detailId.value) loadTranscripts(detailId.value)
  }
}

function toggleTranscript(id: string) {
  const next = new Set(transcriptExpanded.value)
  if (next.has(id)) {
    next.delete(id)
  } else {
    next.add(id)
  }
  transcriptExpanded.value = next
}

async function playRecording() {
  const id = detailId.value
  if (!id || !recording.value?.fileId) return
  try {
    // 批 80：录音字节按 callId 走 aster 端点取（服务端做租户校验），不再直连文件服务
    const res = await downloadCdrRecording(id)
    const blob = res.data as Blob
    if (!blob || blob.size === 0) {
      message.warning('没有可播放的录音')
      return
    }
    const url = URL.createObjectURL(blob)
    window.open(url, '_blank', 'noopener')
    setTimeout(() => URL.revokeObjectURL(url), 60_000)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

/** 只有智能体通话才有 AI 指标，纯 IVR / 人工通话不显示这一块 */
const hasAiInsight = computed(() => Boolean(detail.value?.agentName || detail.value?.modelName))

/** 模型是否真的上报过 token：0 / 空都算没采到，不拿估算值充数 */
const hasTokens = computed(() => Boolean((detail.value?.promptTokens ?? 0) > 0 || (detail.value?.completionTokens ?? 0) > 0))
const totalTokens = computed(() => (detail.value?.promptTokens ?? 0) + (detail.value?.completionTokens ?? 0))

/** 手机端单列时 label 列会被压到两字宽，「客户打断」「接入协议」都会断行，改成不换行让表格自己撑开 */
const mobileLabelStyle = computed(() => (isMobile.value ? { whiteSpace: 'nowrap' } : undefined))

onMounted(() => {
  fetchStats()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <CdrStatsPanel v-model:stats-date="statsDate" :stats="stats" @change="fetchStats" />

    <div class="xf-card xf-card--solid">
      <CdrFilterBar
        v-model:filters-open="filtersOpen"
        v-model:phone="query.phone"
        v-model:type="query.type"
        v-model:state="query.state"
        v-model:hangup-state="query.hangupState"
        v-model:is-transfer="query.isTransfer"
        v-model:has-repeat="query.hasRepeat"
        v-model:range="range"
        v-model:show-more="showMore"
        v-model:export-plain="exportPlain"
        :exporting="exporting"
        :is-mobile="isMobile"
        @search="search"
        @reset="resetQuery"
        @export="exportCsv"
      />

      <CdrRecordTable
        v-if="!isMobile"
        :list="list"
        :loading="loading"
        :empty-text="emptyText"
        :load-error="loadError"
        :has-filter="hasFilter"
        @detail="openDetail"
        @reload="fetchList"
        @reset="resetQuery"
      />

      <CdrMobileCardList
        v-if="isMobile"
        :items="list"
        :loading="loading"
        :empty-description="emptyText"
        :load-error="loadError"
        :has-filter="hasFilter"
        @detail="openDetail"
        @reload="fetchList"
        @reset="resetQuery"
      />

      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="onTableChange"
      />
    </div>

    <CdrDetailDrawer
      v-model:open="detailVisible"
      :detail="detail"
      :detail-loading="detailLoading"
      :recording="recording"
      :turns="turns"
      :turns-loading="turnsLoading"
      :turns-error="turnsError"
      :transcripts="transcripts"
      :transcript-loading="transcriptLoading"
      :transcript-error="transcriptError"
      :transcript-retrying="transcriptRetrying"
      :expanded="transcriptExpanded"
      :is-mobile="isMobile"
      :has-ai-insight="hasAiInsight"
      :has-tokens="hasTokens"
      :total-tokens="totalTokens"
      @play="playRecording"
      @retry-turns="retryTurns"
      @retry-transcripts="retryTranscripts"
      @load-transcripts="loadTranscripts"
      @toggle-transcript="toggleTranscript"
    />
  </div>
</template>
