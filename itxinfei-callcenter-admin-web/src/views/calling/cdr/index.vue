<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Download, Filter, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
import {
  CALL_OUT_TYPE_OPTIONS,
  CALL_STATE_OPTIONS,
  CALL_TYPE_OPTIONS,
  HANGUP_STATE_OPTIONS,
  MESSAGE_TYPE_OPTIONS,
  amdLabel,
  amdTag,
  exportCdrCsv,
  getCdrDetail,
  getCdrRecording,
  getCdrStats,
  getCdrTranscripts,
  getCdrTurns,
  pageCdrRecords,
  retryCdrTranscript,
  TRANSCRIPT_STATUS_OPTIONS,
  type CdrDetail,
  type CdrRecord,
  type CdrTranscript,
  type CdrTurn,
  type CdrRecording,
  type CdrStats,
  type CdrQuery
} from '@/apis/cdr'
import { getErrorMessage } from '@/utils/error'
import { resourceRequest } from '@/utils/request'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'

const today = dayjs()
/** Element Plus 日期组件绑的是字符串，提交口径与原 dayjs.format() 输出保持一致 */
const DATETIME_TEXT = 'YYYY-MM-DD HH:mm:ss'
const DATE_TEXT = 'YYYY-MM-DD'
const { isMobile } = useViewport()
/** 1200 以下内容区只剩 950 出头，十列固定宽塞不下，收掉「线路/挂断原因/转人工」三列 —— 它们详情里有 */
const { isMobile: isNarrowTable } = useViewport(1200)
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
  total: total.value,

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
  range.value = [dayjs().startOf('day').format(DATETIME_TEXT), dayjs().endOf('day').format(DATETIME_TEXT)]
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

/** 与后端口径一致：连续两轮几乎同话才算一次重复，>0 就是念稿 */
function isRepeated(record: CdrRecord) {
  return (record.repeatCount ?? 0) > 0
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

function transcriptStatusLabel(status?: number) {
  return TRANSCRIPT_STATUS_OPTIONS.find((item) => item.value === status)?.label ?? '—'
}

function transcriptStatusColor(status?: number) {
  if (status === 1) return 'green'
  if (status === 2) return 'red'
  return 'orange'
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
  if (!recording.value?.url) return
  try {
    const res = await resourceRequest.get<string>(recording.value.url)
    if (res.data) {
      window.open(res.data, '_blank', 'noopener')
    } else {
      message.warning('文件服务未返回可访问地址')
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function typeLabel(value?: number) {
  return CALL_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

function outTypeLabel(value?: number) {
  return CALL_OUT_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? ''
}

function stateLabel(value?: number) {
  return CALL_STATE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

function hangupLabel(value?: number) {
  return HANGUP_STATE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

/** 状态列副行只在挂断标签/原因/AMD 任一存在时渲染，避免空行占高 */
function hasHangupExtra(record: CdrRecord) {
  return Boolean(record.hangupState || record.hangupCause || amdTag(record.amdStatus))
}

function showHangupTag(record: CdrRecord) {
  return Boolean(record.hangupState)
}

function messageTypeLabel(value?: number) {
  return MESSAGE_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

function stateColor(value?: number) {
  if (value === 2 || value === 102) return 'green'
  if (value === 1 || value === 101) return 'blue'
  if (value === 3) return 'orange'
  return 'default'
}

function hangupColor(value?: number) {
  if (value === 1000) return 'green'
  /** 机器应答：接通了但对面是留言信箱/传真，按未触达处理，标红提示 */
  if (value === 1003) return 'red'
  if (value === 9999) return 'red'
  if (value === 1001) return 'default'
  return 'orange'
}

/** 后端 CallInfoDO 的时间字段是 java.util.Date，会序列化成毫秒时间戳，不能直接交给 dayjs 当字符串解析 */
function parseCallTime(value?: string | number | null) {
  if (value === undefined || value === null || value === '') return null
  const raw = typeof value === 'string' && /^\d{10,13}$/.test(value) ? Number(value) : value
  const parsed = dayjs(raw)
  return parsed.isValid() ? parsed : null
}

function formatTime(value?: string | number) {
  if (!value) return '—'
  const parsed = parseCallTime(value)
  return parsed ? parsed.format('YYYY-MM-DD HH:mm:ss') : String(value)
}

function formatListTime(value?: string | number) {
  if (!value) return '—'
  const parsed = parseCallTime(value)
  return parsed ? parsed.format('MM-DD HH:mm') : String(value)
}

function callDuration(record?: CdrRecord | CdrDetail | null) {
  const answered = parseCallTime(record?.answerTime)
  const hangup = parseCallTime(record?.hangupTime)
  if (!answered || !hangup) return '—'
  return formatSeconds(Math.max(0, hangup.diff(answered, 'second')))
}

function formatSeconds(seconds?: number) {
  if (seconds === undefined || seconds === null) return '—'
  const min = Math.floor(seconds / 60)
  const sec = seconds % 60
  return min > 0 ? `${min}分${sec}秒` : `${sec}秒`
}

/** 成本以元为单位，单通通常只有几分几厘，4 位小数够看；再小就留 6 位，别显示成 0.0000 */
function formatCost(cost?: number) {
  const value = cost ?? 0
  if (value <= 0) return '—'
  return value < 0.0001 ? `¥${value.toFixed(6)}` : `¥${value.toFixed(4)}`
}

/** 模型接入协议，取值来自后端 ModelDO.protocol */
const PROTOCOL_LABELS: Record<string, string> = {
  'openai-realtime': '实时语音（OpenAI 兼容）',
  'volc-realtime': '火山实时语音',
  cascaded: '级联（ASR + 大模型 + TTS）'
}

function protocolLabel(value?: string) {
  if (!value) return '—'
  return PROTOCOL_LABELS[value] ?? value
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
    <div class="stats-head">
      <span class="stats-head__title">通话概览</span>
      <div class="stats-head__right">
        <span class="stats-head__hint">统计日期</span>
        <el-date-picker v-model="statsDate" :clearable="false" value-format="YYYY-MM-DD" @change="fetchStats" />
      </div>
    </div>

    <div class="stats-grid">
      <div class="xf-card stat-card">
        <div class="stat-card__label">通话总量</div>
        <div class="stat-card__value">{{ stats?.totalCalls ?? 0 }}</div>
        <div class="stat-card__foot">
          呼入 {{ stats?.inboundCalls ?? 0 }} · 呼出 {{ stats?.outboundCalls ?? 0 }}
        </div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">接通率</div>
        <div class="stat-card__value">{{ (stats?.answerRate ?? 0).toFixed(2) }}<span>%</span></div>
        <div class="stat-card__foot">已接听 {{ stats?.answeredCalls ?? 0 }} 通</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">AI 完成率</div>
        <div class="stat-card__value">{{ (stats?.aiRate ?? 0).toFixed(2) }}<span>%</span></div>
        <div class="stat-card__foot">AI 独立完成 {{ stats?.aiCalls ?? 0 }} 通 · 转人工 {{ stats?.transferCalls ?? 0 }} 通</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">平均通话时长</div>
        <div class="stat-card__value">{{ formatSeconds(stats?.avgDurationSeconds) }}</div>
        <div class="stat-card__foot">按已接听通话计算</div>
      </div>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <el-tooltip content="通话记录由 Asterisk 呼叫链路自动写入，这里只读查询。录音数字标识对应文件服务记录，路径标识为 Asterisk 本地录音路径。">
            <el-button type="text" circle aria-label="通话记录说明">
              <QuestionFilled />
            </el-button>
          </el-tooltip>
        </span>
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">号码</span>
            <el-input class="xf-w-150" v-model="query.phone" clearable placeholder="支持模糊" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">类型</span>
            <el-select class="xf-w-120"
 v-model="query.type"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in CALL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">时间</span>
            <el-date-picker
              v-model="range"
              type="datetimerange"
              value-format="YYYY-MM-DD HH:mm:ss"
              :format="isMobile ? 'MM-DD HH:mm' : 'YYYY-MM-DD HH:mm'"
              start-placeholder="开始时间"
              end-placeholder="结束时间"
              class="xf-w-range"
              :clearable="false"
            />
          </div>
        </template>
        <el-button type="primary" @click="search">
          <Search />
          查询
        </el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <el-button v-if="!isMobile || filtersOpen" type="link" @click="showMore = !showMore">
          {{ showMore ? '收起筛选' : '更多筛选' }}
        </el-button>
        <div class="toolbar__actions">
          <el-checkbox v-model:checked="exportPlain">
            完整号码
            <el-tooltip content="勾选后导出未脱敏的完整手机号，点击导出需二次确认">
              <QuestionFilled />
            </el-tooltip>
          </el-checkbox>
          <el-button :loading="exporting" :aria-label="isMobile ? '导出' : undefined" @click="exportCsv">
            <Download />
            <span v-if="!isMobile">导出</span>
          </el-button>
        </div>
      </div>

      <div v-if="showMore" class="toolbar toolbar--more">
        <div class="xf-field">
          <span class="xf-field__label">状态</span>
          <el-select class="xf-w-130"
 v-model="query.state"
 clearable
 placeholder="全部"
            
          >
<el-option v-for="(opt, optIdx) in CALL_STATE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </div>
        <div class="xf-field">
          <span class="xf-field__label">挂断</span>
          <el-select class="xf-w-140"
 v-model="query.hangupState"
 clearable
 placeholder="全部"
            
          >
<el-option v-for="(opt, optIdx) in HANGUP_STATE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </div>
        <div class="xf-field">
          <span class="xf-field__label">转人工</span>
          <el-select class="xf-w-120"
 v-model="query.isTransfer"
 clearable
 placeholder="全部"
            
          >
<el-option v-for="(opt, optIdx) in [
              { label: '已转人工', value: true },
              { label: '未转人工', value: false }
            ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </div>
        <div class="xf-field">
          <span class="xf-field__label">话术重复</span>
          <el-select class="xf-w-120"
 v-model="query.hasRepeat"
 clearable
 placeholder="全部"
            
          >
<el-option v-for="(opt, optIdx) in [
              { label: '有重复（念稿）', value: true },
              { label: '无重复', value: false }
            ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" label="通话时间" width="110">
        <template #default="{ row }">
        <el-tooltip :content="formatTime(row.callTime)">{{ formatListTime(row.callTime) }}</el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="类型" width="80">
        <template #default="{ row }">
        <el-tag>{{ typeLabel(row.type) }}</el-tag>
        <el-tag v-if="row.outType" :type="xfTagType('blue')">{{ outTypeLabel(row.outType) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="phone" label="号码" width="150">
        <template #default="{ row }">
        {{ row.phone || '—' }}
        <el-tag v-if="isRepeated(row)" :type="xfTagType('volcano')">念稿×{{ row.repeatCount }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="extension" label="坐席/分机" width="100">
        <template #default="{ row }">
        {{ row.extension || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="96">
        <template #default="{ row }">
        <el-tag :type="xfTagType(stateColor(row.state))">{{ stateLabel(row.state) }}</el-tag>
        <div v-if="hasHangupExtra(row)" class="state-extra">
        <el-tag v-if="showHangupTag(row)" :type="xfTagType(hangupColor(row.hangupState))">
        {{ hangupLabel(row.hangupState) }}
        </el-tag>
        <span v-if="row.hangupCause" class="cause">{{ row.hangupCause }}</span>
        <el-tag v-if="amdTag(row.amdStatus)" :type="xfTagType(amdTag(row.amdStatus)!.color)">
        {{ amdTag(row.amdStatus)!.label }}
        </el-tag>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="通话时长" width="90" align="right">
        <template #default="{ row }">
        {{ callDuration(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="80">
        <template #default="{ row }">
        <a @click="openDetail(row)">详情</a>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="通话时间" width="116">
        <template #default="{ row }">
        <el-tooltip :content="formatTime(row.callTime)">{{ formatListTime(row.callTime) }}</el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="类型" width="88">
        <template #default="{ row }">
        <el-tag>{{ typeLabel(row.type) }}</el-tag>
        <el-tag v-if="row.outType" :type="xfTagType('blue')">{{ outTypeLabel(row.outType) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="phone" label="号码" width="160">
        <template #default="{ row }">
        {{ row.phone || '—' }}
        <el-tag v-if="isRepeated(row)" :type="xfTagType('volcano')">念稿×{{ row.repeatCount }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="extension" label="坐席/分机" width="104">
        <template #default="{ row }">
        {{ row.extension || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="channelLine" label="线路" width="140" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态" width="150">
        <template #default="{ row }">
        <el-tag :type="xfTagType(stateColor(row.state))">{{ stateLabel(row.state) }}</el-tag>
        <div v-if="hasHangupExtra(row)" class="state-extra">
        <el-tag v-if="showHangupTag(row)" :type="xfTagType(hangupColor(row.hangupState))">
        {{ hangupLabel(row.hangupState) }}
        </el-tag>
        <span v-if="row.hangupCause" class="cause">{{ row.hangupCause }}</span>
        <el-tag v-if="amdTag(row.amdStatus)" :type="xfTagType(amdTag(row.amdStatus)!.color)">
        {{ amdTag(row.amdStatus)!.label }}
        </el-tag>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="通话时长" width="92" align="right">
        <template #default="{ row }">
        {{ callDuration(row) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="88">
        <template #default="{ row }">
        <a @click="openDetail(row)">详情</a>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <el-pagination
        :current-page="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
        @change="onTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #empty-action>
            <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
            <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.phone || '—' }}</div>
                <div class="xf-mcard__sub">{{ formatTime(item.callTime) }}</div>
              </div>
              <el-space direction="vertical" align="end" :size="4">
                <el-tag :type="xfTagType(stateColor(item.state))">{{ stateLabel(item.state) }}</el-tag>
                <el-tag>{{ typeLabel(item.type) }}</el-tag>
                <el-tag v-if="isRepeated(item)" :type="xfTagType('volcano')">念稿×{{ item.repeatCount }}</el-tag>
                <el-tag v-if="amdTag(item.amdStatus)" :type="xfTagType(amdTag(item.amdStatus)!.color)">
                  {{ amdTag(item.amdStatus)!.label }}
                </el-tag>
              </el-space>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>坐席/分机</label>
                <span>{{ item.extension || '—' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>时长</label>
                <span>{{ callDuration(item) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>线路</label>
                <span>{{ item.channelLine || '—' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>转人工</label>
                <span>{{ item.isTransfer ? '是' : '否' }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>挂断</label>
                <span>{{ hangupLabel(item.hangupState) }}{{ item.hangupCause ? ' / ' + item.hangupCause : '' }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>应答方</label>
                <span :class="{ 'cdr-amd-warn': amdTag(item.amdStatus) }">{{ amdLabel(item.amdStatus) }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openDetail(item)">详情</a>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="handleMobilePage"
        />
      </template>
    </div>

    <el-drawer
 v-model="detailVisible"
 title="通话详情"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <div class="xf-spin-box"  v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions border :column="isMobile ? 1 : 2" size="small" >
            <el-descriptions-item label="通话时间">{{ formatTime(detail.callTime) }}</el-descriptions-item>
            <el-descriptions-item label="通话类型">
              {{ typeLabel(detail.type) }}
              <span v-if="detail.outType"> / {{ outTypeLabel(detail.outType) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="号码">{{ detail.phone || '—' }}</el-descriptions-item>
            <el-descriptions-item label="坐席/分机">{{ detail.extension || '—' }}</el-descriptions-item>
            <el-descriptions-item label="线路">{{ detail.channelLine || '—' }}</el-descriptions-item>
            <el-descriptions-item label="通话链路">{{ detail.linkedId || '—' }}</el-descriptions-item>
            <el-descriptions-item label="响铃时间">{{ formatTime(detail.ringTime) }}</el-descriptions-item>
            <el-descriptions-item label="接听时间">{{ formatTime(detail.answerTime) }}</el-descriptions-item>
            <el-descriptions-item label="挂断时间">{{ formatTime(detail.hangupTime) }}</el-descriptions-item>
            <el-descriptions-item label="通话时长">{{ callDuration(detail) }}</el-descriptions-item>
            <el-descriptions-item label="挂断状态">
              <el-tag :type="xfTagType(hangupColor(detail.hangupState))">{{ hangupLabel(detail.hangupState) }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="应答方">
              <el-tag v-if="detail.amdStatus" :type="xfTagType(amdTag(detail.amdStatus)?.color || 'green')">
                {{ amdLabel(detail.amdStatus) }}
              </el-tag>
              <span v-else class="cdr-ai-hint">未检测（非 AMD 链路或未接通）</span>
            </el-descriptions-item>
            <el-descriptions-item label="挂断原因">{{ detail.hangupCause || '—' }}</el-descriptions-item>
            <el-descriptions-item label="主动挂断方">{{ detail.hangupUser || '—' }}</el-descriptions-item>
            <el-descriptions-item label="是否转人工">{{ detail.isTransfer ? '是' : '否' }}</el-descriptions-item>
            <el-descriptions-item label="录音标识" :span="2">
              <template v-if="recording?.fileId">
                <a v-if="recording.url" @click="playRecording">{{ recording.fileId }}（打开录音）</a>
                <span v-else>{{ recording.fileId }}</span>
              </template>
              <span v-else>无录音</span>
            </el-descriptions-item>
          </el-descriptions>

          <template v-if="hasAiInsight">
            <el-divider content-position="left">AI 通话</el-divider>
            <el-descriptions border :column="isMobile ? 1 : 2" size="small" >
              <el-descriptions-item label="智能体">{{ detail.agentName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="模型">{{ detail.modelName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="接入协议">{{ protocolLabel(detail.modelProtocol) }}</el-descriptions-item>
              <el-descriptions-item label="音色">{{ detail.voice || '—' }}</el-descriptions-item>
              <el-descriptions-item label="对话轮次">
                {{ detail.messageCount ?? 0 }} 条
                <span class="cdr-ai-hint">
                  客户 {{ detail.userMessageCount ?? 0 }} / 机器人 {{ detail.botMessageCount ?? 0 }}
                </span>
              </el-descriptions-item>
              <el-descriptions-item label="当日用量">
                {{ detail.usageDate || '—' }} 已用 {{ formatSeconds(detail.usageSecondsToday) }}，累计 {{ detail.usageCallCountToday ?? 0 }} 通<template
 v-if="(detail.usageCostToday ?? 0) > 0"
                >，成本 {{ formatCost(detail.usageCostToday) }}</template>
              </el-descriptions-item>
              <el-descriptions-item label="Token">
                <template v-if="hasTokens">
                  输入 {{ detail.promptTokens }} / 输出 {{ detail.completionTokens }}，合计 {{ totalTokens }}
                </template>
                <span v-else class="cdr-ai-hint">模型未上报用量</span>
              </el-descriptions-item>
              <el-descriptions-item label="Token 成本">
                <template v-if="hasTokens && (detail.tokenCost ?? 0) > 0">{{ formatCost(detail.tokenCost) }}</template>
                <span v-else class="cdr-ai-hint">{{ hasTokens ? '模型未配置单价' : '—' }}</span>
              </el-descriptions-item>
              <el-descriptions-item label="客户打断">{{ detail.interruptCount ?? 0 }} 次</el-descriptions-item>
              <el-descriptions-item label="话术重复">
                <template v-if="(detail.repeatCount ?? 0) > 0">
                  <span class="cdr-ai-warn">{{ detail.repeatCount }} 次</span>
                  <span class="cdr-ai-hint">模型在念稿循环，建议查提示词与模型能力</span>
                </template>
                <span v-else>0 次</span>
              </el-descriptions-item>
            </el-descriptions>
          </template>

          <template v-if="hasAiInsight">
            <el-divider content-position="left">实时轮次</el-divider>
            <div v-if="turnsLoading" class="xf-spin" ></div>
            <EmptyState v-else-if="turnsError" compact description="轮次暂时取不到，稍后重试">
              <template #action>
                <el-button size="small" @click="retryTurns">重新加载</el-button>
              </template>
            </EmptyState>
            <div v-else-if="turns.length" class="turn-list">
              <div v-for="item in turns" :key="item.id" class="turn-item">
                <div class="turn-item__head">
                  <span class="turn-item__seq">第 {{ item.seq ?? '—' }} 轮</span>
                  <span class="turn-item__time">{{ formatTime(item.createTime) }}</span>
                  <el-tag v-if="item.interrupted" :type="xfTagType('orange')">已打断</el-tag>
                </div>
                <div class="turn-item__line">
                  <span class="turn-item__role">客户</span>
                  <span class="turn-item__text">{{ item.userText || '—' }}</span>
                </div>
                <div class="turn-item__line">
                  <span class="turn-item__role turn-item__role--bot">机器人</span>
                  <span class="turn-item__text turn-item__text--bot">{{ item.botText || '（未应答）' }}</span>
                </div>
              </div>
            </div>
            <EmptyState v-else compact description="还没有实时轮次留档，AI 通话会逐轮记录客户与机器人的对话" />
          </template>

          <el-divider content-position="left">对话明细</el-divider>
          <div v-if="detail.messages?.length" class="message-list">
            <div
 v-for="item in detail.messages"
              :key="item.id"
 class="message-item"
              :class="{ 'message-item--agent': item.type === 1 }"
            >
              <div class="message-item__meta">
                <el-tag :type="xfTagType(item.type === 0 ? 'blue' : item.type === 2 ? 'orange' : 'green')">
                  {{ messageTypeLabel(item.type) }}
                </el-tag>
                <span>{{ formatTime(item.createTime) }}</span>
              </div>
              <div class="message-item__text">{{ item.message || '（无文本）' }}</div>
            </div>
          </div>
          <EmptyState v-else compact description="无对话明细" />

          <el-divider content-position="left">转接链路</el-divider>
          <el-table v-if="detail.transfers?.length" :data="detail.transfers" row-key="id" size="small">
<el-table-column label="时间">
        <template #default="{ row }">
        {{ formatTime(row.readyTime) }}
        </template>
        </el-table-column>
        <el-table-column prop="extension" label="分机">
        <template #default="{ row }">
        {{ row.extension || '—' }}
        </template>
        </el-table-column>
        <el-table-column prop="queue" label="队列">
        <template #default="{ row }">
        {{ row.queue || '—' }}
        </template>
        </el-table-column>
        <el-table-column label="状态">
        <template #default="{ row }">
        {{ stateLabel(row.state) }}
        </template>
        </el-table-column>
        <el-table-column label="挂断状态">
        <template #default="{ row }">
        {{ hangupLabel(row.hangupState) }}
        </template>
        </el-table-column>
      </el-table>
          <EmptyState v-else compact description="无转接记录" />

          <template v-if="detail.fileId">
            <el-divider content-position="left">录音转写</el-divider>
            <div class="transcript-toolbar">
              <el-button size="small" :loading="transcriptRetrying" @click="retryTranscripts">重新转写</el-button>
              <span class="cdr-ai-hint">人工坐席通话由录音 ASR 生成全文；一段录音一条</span>
            </div>
            <div v-if="transcriptLoading" class="xf-spin" ></div>
            <EmptyState v-else-if="transcriptError" compact description="转写暂时取不到，稍后重试">
              <template #action>
                <el-button size="small" @click="loadTranscripts(detail.id)">重新加载</el-button>
              </template>
            </EmptyState>
            <div v-else-if="transcripts.length" class="transcript-list">
              <div v-for="item in transcripts" :key="item.id" class="transcript-item">
                <div class="transcript-item__head">
                  <el-tag :type="xfTagType(transcriptStatusColor(item.status))">{{ transcriptStatusLabel(item.status) }}</el-tag>
                  <span class="transcript-item__meta">引擎 {{ item.engine || '—' }}</span>
                  <span v-if="item.sentenceCount" class="transcript-item__meta">{{ item.sentenceCount }} 句</span>
                  <span v-if="item.durationSeconds" class="transcript-item__meta">
                    {{ formatSeconds(item.durationSeconds) }}
                  </span>
                  <span class="cdr-ai-hint">更新于 {{ formatTime(item.updateTime) }}</span>
                </div>
                <div v-if="item.errorMsg" class="transcript-item__error">{{ item.errorMsg }}</div>
                <div
 class="transcript-item__text"
                  :class="{ 'transcript-item__text--collapsed': !transcriptExpanded.has(item.id) }"
                >
                  {{ item.textContent || '（无文本）' }}
                </div>
                <el-button
 v-if="item.textContent"
 type="link"
 size="small"
 class="transcript-item__toggle"
                  @click="toggleTranscript(item.id)"
                >
                  {{ transcriptExpanded.has(item.id) ? '收起' : '展开全部' }}
                </el-button>
              </div>
            </div>
            <EmptyState
 v-else
 compact
 description="暂无转写记录，录音结束后会自动转写；也可以点「重新转写」手动触发"
            />
          </template>
        </template>
        <EmptyState v-else-if="!detailLoading" compact description="未获取到通话详情" />
      </div>
    </el-drawer>
  </div>
</template>

<style scoped lang="less">
/* 统计口径归 KPI 卡自己，不再混进筛选工具条 */
.stats-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap-xs);
}

.stats-head__title {
  font-size: var(--xf-font-sm);
  font-weight: 600;
  color: var(--xf-text-1);
}

.stats-head__right {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.stats-head__hint {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

/* 桌面与筛选框同行；手机独占一行，避免「查询」挤在两个日期中间 */
.toolbar__actions {
  display: flex;
  gap: var(--xf-gap-xs);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);
}

.stat-card {
  padding: var(--xf-gap-md) var(--xf-gap-lg);

  &__label {
    font-size: var(--xf-font-sm);
    color: var(--xf-text-3);
  }

  &__value {
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-xl);
    font-weight: 600;
    line-height: 1.2;
    color: var(--xf-text-1);

    span {
      margin-left: var(--xf-gap-hair);
      font-size: var(--xf-font);
      color: var(--xf-text-3);
    }
  }

  &__foot {
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }
}

.toolbar__right {
  display: inline-flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.state-extra {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap-xs);
}

.cause {
  display: inline-block;
  max-width: 190px;
  overflow: hidden;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
}

.cdr-ai-hint {
  margin-left: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.cdr-ai-warn {
  color: var(--xf-danger);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

/* 移动端卡片：应答方为机器应答时标红 */
.cdr-amd-warn {
  color: var(--xf-danger);
}

.turn-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  max-height: 420px;
  padding: var(--xf-gap-2xs);
  overflow-y: auto;
}

.transcript-toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap);
}

.transcript-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  max-height: 480px;
  padding: var(--xf-gap-2xs);
  overflow-y: auto;
}

.transcript-item {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);

  &__head {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--xf-gap-xs);
  }

  &__meta {
    font-size: var(--xf-font-sm);
    color: var(--xf-text-2);
    font-variant-numeric: tabular-nums;
  }

  &__error {
    font-size: var(--xf-font-sm);
    color: var(--xf-danger);
  }

  /* 长全文默认折叠到六行，点「展开全部」放开；不止一屏时区块内部滚动 */
  &__text {
    font-size: var(--xf-font);
    line-height: 1.6;
    color: var(--xf-text-1);
    white-space: pre-wrap;

    &--collapsed {
      display: -webkit-box;
      overflow: hidden;
      -webkit-line-clamp: 6;
      -webkit-box-orient: vertical;
    }
  }

  &__toggle {
    align-self: flex-start;
    padding: 0;
  }
}

.turn-item {
  padding: var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);

  &__head {
    display: flex;
    align-items: center;
    gap: var(--xf-gap-xs);
    margin-bottom: var(--xf-gap-xs);
  }

  &__seq {
    font-size: var(--xf-font-sm);
    font-weight: 600;
    color: var(--xf-text-1);
  }

  &__time {
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }

  &__line {
    display: flex;
    align-items: flex-start;
    gap: var(--xf-gap-xs);
  }

  &__role {
    flex: none;
    font-size: var(--xf-font-xs);
    line-height: 22px;
    color: var(--xf-text-3);
  }

  &__role--bot {
    color: var(--xf-primary-ink);
  }

  &__text {
    flex: 1 1 auto;
    min-width: 0;
    font-size: var(--xf-font);
    line-height: 22px;
    color: var(--xf-text-2);
    word-break: break-word;
  }
}

.message-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  max-height: 360px;
  padding: var(--xf-gap-2xs) var(--xf-gap-hair);
  overflow-y: auto;
}

.message-item {
  max-width: 78%;
  padding: var(--xf-gap) var(--xf-gap);
  background: var(--xf-primary-tint);
  border-radius: var(--xf-radius);

  &--agent {
    margin-left: auto;
    background: var(--xf-success-tint);
  }

  &__meta {
    display: flex;
    align-items: center;
    gap: var(--xf-gap-xs);
    margin-bottom: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }

  &__text {
    font-size: var(--xf-font-sm);
    line-height: 1.7;
    color: var(--xf-text-1);
    word-break: break-all;
  }
}

@media (max-width: 1200px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

</style>
