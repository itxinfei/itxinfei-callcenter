<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { FilterOutlined, PlusOutlined, QuestionCircleOutlined, ReloadOutlined, SearchOutlined, SettingOutlined, ThunderboltOutlined } from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import {
  DEFAULT_QUALITY_RULES,
  QUALITY_LEVEL_COLORS,
  QUALITY_LEVEL_LABELS,
  QUALITY_LEVEL_OPTIONS,
  QUALITY_SOURCE_COLORS,
  QUALITY_SOURCE_LABELS,
  QUALITY_TEXT_SOURCE_OPTIONS,
  autoInspectQuality,
  cloneQualityRules,
  createQuality,
  getQuality,
  getQualitySetting,
  getQualitySummary,
  pageQuality,
  parseQualityRules,
  removeQuality,
  rulesMaxTotal,
  saveQualitySetting,
  scoreLevelByRules,
  stringifyQualityRules,
  updateQuality,
  pageQualityAppeal,
  submitQualityAppeal,
  reviewQualityAppeal,
  QUALITY_APPEAL_STATUS_LABELS,
  QUALITY_APPEAL_STATUS_COLORS,
  type QualityAppeal,
  type QualityInspect,
  type QualityRules,
  type QualitySetting,
  type QualitySummary
} from '@/apis/quality'
import { listModelOptions, type ModelOption } from '@/apis/model'
import { getCdrDetail, getCdrRecording, type CdrDetail } from '@/apis/cdr'
import { getErrorMessage } from '@/utils/error'
import { getUser } from '@/utils/auth'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出质检列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有质检记录" */
const loadError = ref(false)
const list = ref<QualityInspect[]>([])
const total = ref(0)
const summaryLoading = ref(false)
const summary = ref<QualitySummary | null>(null)
const query = reactive({
  callId: '' as string,
  extension: '',
  level: undefined as number | undefined,
  inspector: '',
  pageNum: 1,
  pageSize: 20
})

/** 十列固定宽合计 1112，视口要 1384 以上才放得下（侧栏 240 + 内边距 32）；1400 以下一律走六列精简版 */
const { isMobile: isNarrowTable } = useViewport(1400)

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '客户号码', dataIndex: 'phone', width: 120 },
        { title: '分机', dataIndex: 'extension', width: 70 },
        { title: '总分', key: 'totalScore', width: 64 },
        { title: '等级', key: 'level', width: 84 },
        { title: '质检人', dataIndex: 'inspector', width: 84 },
        { title: '操作', key: 'action', width: 150 }
      ]
    : [
        { title: '通话ID', dataIndex: 'callId', width: 150, ellipsis: true },
        { title: '客户号码', dataIndex: 'phone', width: 120 },
        { title: '分机', dataIndex: 'extension', width: 70 },
        { title: '通话时间', key: 'callTime', width: 150 },
        { title: '总分', key: 'totalScore', width: 64 },
        { title: '等级', key: 'level', width: 84 },
        { title: '来源', key: 'source', width: 80 },
        { title: '质检人', dataIndex: 'inspector', width: 84 },
        { title: '质检时间', key: 'createTime', width: 150 },
        { title: '操作', key: 'action', width: 160 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

function levelLabel(value?: number | string) {
  if (value === undefined || value === '') return '—'
  return QUALITY_LEVEL_LABELS[Number(value)] ?? `等级 ${value}`
}

function levelColor(value?: number | string) {
  return QUALITY_LEVEL_COLORS[Number(value)] ?? 'default'
}

/** 来源：历史记录没有 source 字段，一律按人工展示 */
function sourceLabel(value?: number | string) {
  const key = value === undefined || value === '' ? 1 : Number(value)
  return QUALITY_SOURCE_LABELS[key] ?? '人工'
}

function sourceColor(value?: number | string) {
  const key = value === undefined || value === '' ? 1 : Number(value)
  return QUALITY_SOURCE_COLORS[key] ?? 'default'
}

function formatTime(value?: string | number) {
  if (!value) return '—'
  const raw = typeof value === 'string' && /^\d{10,13}$/.test(value) ? Number(value) : value
  const parsed = dayjs(raw)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : String(value)
}

function formatShortTime(value?: string | number) {
  if (!value) return '—'
  const raw = typeof value === 'string' && /^\d{10,13}$/.test(value) ? Number(value) : value
  const parsed = dayjs(raw)
  return parsed.isValid() ? parsed.format('MM-DD HH:mm') : String(value)
}

const hasFilter = computed(
  () =>
    Boolean(query.callId.trim()) ||
    Boolean(query.extension.trim()) ||
    Boolean(query.inspector.trim()) ||
    query.level !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '质检列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有质检记录，换个条件再试'
      : '还没有质检记录，从一通有录音的通话开始'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageQuality({
      ...query,
      callId: query.callId.trim() || undefined
    })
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

async function fetchSummary() {
  summaryLoading.value = true
  try {
    const res = await getQualitySummary()
    summary.value = res.data ?? null
  } catch (e) {
    summary.value = null
    message.error(getErrorMessage(e))
  } finally {
    summaryLoading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.callId = ''
  query.extension = ''
  query.level = undefined
  query.inspector = ''
  query.pageNum = 1
  fetchList()
}

function onTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

const formVisible = ref(false)
const formLoading = ref(false)
const callLoading = ref(false)
const editingId = ref<Id | null>(null)
const callSummary = ref<CdrDetail | null>(null)
const recordingUrl = ref('')
const form = reactive({
  callId: '',
  scoreService: 16,
  scoreBusiness: 16,
  scoreStandard: 16,
  scoreEmotion: 16,
  scoreRecord: 16,
  inspector: '',
  comment: ''
})

// ── 评分规则：维度名称/满分/等级线都从后台设置读，人工打分表单跟着规则走 ──
const SCORE_FIELDS = ['scoreService', 'scoreBusiness', 'scoreStandard', 'scoreEmotion', 'scoreRecord'] as const
const rules = ref<QualityRules>(cloneQualityRules(DEFAULT_QUALITY_RULES))
const scoreRows = computed(() =>
  rules.value.dimensions.map((dim, index) => ({
    field: SCORE_FIELDS[index],
    label: dim.name,
    hint: dim.hint,
    max: dim.max
  }))
)
const rulesMax = computed(() => rulesMaxTotal(rules.value))

/** 读不到设置就按内置默认，打分页面永远能开 */
async function loadRules() {
  try {
    const res = await getQualitySetting()
    rules.value = parseQualityRules(res.data?.rules)
  } catch {
    rules.value = cloneQualityRules(DEFAULT_QUALITY_RULES)
  }
}

const totalScore = computed(
  () =>
    Number(form.scoreService || 0) +
    Number(form.scoreBusiness || 0) +
    Number(form.scoreStandard || 0) +
    Number(form.scoreEmotion || 0) +
    Number(form.scoreRecord || 0)
)

const previewLevel = computed(() => scoreLevelByRules(totalScore.value, rules.value))

function resetForm() {
  form.callId = ''
  form.scoreService = Math.round(rules.value.dimensions[0].max * 0.8)
  form.scoreBusiness = Math.round(rules.value.dimensions[1].max * 0.8)
  form.scoreStandard = Math.round(rules.value.dimensions[2].max * 0.8)
  form.scoreEmotion = Math.round(rules.value.dimensions[3].max * 0.8)
  form.scoreRecord = Math.round(rules.value.dimensions[4].max * 0.8)
  form.inspector = getUser()?.userName || getUser()?.loginId || ''
  form.comment = ''
  callSummary.value = null
  recordingUrl.value = ''
}

/** 读通话摘要与录音地址；录音缺失时只给提示，不挡质检填写 */
async function loadCall(callId: string) {
  if (!callId) {
    message.warning('先填写通话记录ID')
    return
  }
  callLoading.value = true
  callSummary.value = null
  recordingUrl.value = ''
  try {
    const res = await getCdrDetail(callId)
    callSummary.value = res.data ?? null
    if (res.data?.fileId) {
      try {
        const rec = await getCdrRecording(callId)
        recordingUrl.value = rec.data?.url ?? ''
      } catch (e) {
        recordingUrl.value = ''
      }
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    callLoading.value = false
  }
}

// ── 质检设置：用哪家模型、开不开自动质检，全部在后台改，不动代码 ──
const settingVisible = ref(false)
const settingLoading = ref(false)
const settingSaving = ref(false)
const modelOptions = ref<ModelOption[]>([])
const settingForm = reactive<QualitySetting>({
  enabled: 0,
  modelId: null,
  source: 'TEXT',
  inspector: 'AI质检',
  prompt: '',
  minSeconds: 10,
  autoSampleEnabled: 0,
  autoSampleRatio: 10
})
/** 设置弹窗里正在编辑的规则副本，点保存才生效，避免改到一半页面上已经变了 */
const settingRules = ref<QualityRules>(cloneQualityRules(DEFAULT_QUALITY_RULES))

async function openSetting() {
  settingVisible.value = true
  settingLoading.value = true
  try {
    const [settingRes, modelRes] = await Promise.all([
      getQualitySetting(),
      listModelOptions().catch(() => null)
    ])
    modelOptions.value = modelRes?.data ?? []
    const setting = settingRes.data
    if (setting) {
      settingForm.enabled = Number(setting.enabled ?? 0)
      settingForm.modelId = setting.modelId ?? null
      settingForm.source = setting.source || 'TEXT'
      settingForm.inspector = setting.inspector || 'AI质检'
      settingForm.prompt = setting.prompt || ''
      settingForm.minSeconds = Number(setting.minSeconds ?? 10)
      settingForm.autoSampleEnabled = Number(setting.autoSampleEnabled ?? 0)
      settingForm.autoSampleRatio = Number(setting.autoSampleRatio ?? 10)
      settingRules.value = parseQualityRules(setting.rules)
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    settingLoading.value = false
  }
}

function toggleEnabled(checked: boolean) {
  settingForm.enabled = checked ? 1 : 0
}

function toggleAutoSample(checked: boolean) {
  settingForm.autoSampleEnabled = checked ? 1 : 0
}

async function submitSetting() {
  if (Number(settingForm.enabled) === 1 && !settingForm.modelId) {
    message.warning('开启自动质检前先选一个质检模型')
    return
  }
  if (Number(settingForm.autoSampleEnabled) === 1) {
    const ratio = Number(settingForm.autoSampleRatio)
    if (!Number.isInteger(ratio) || ratio < 1 || ratio > 100) {
      message.warning('自动抽检比例需为 1-100 的整数')
      return
    }
  }
  for (const dim of settingRules.value.dimensions) {
    if (!String(dim.name || '').trim()) {
      message.warning('每个评分维度都要填名称')
      return
    }
  }
  if (settingRules.value.excellent <= settingRules.value.pass) {
    message.warning('优秀线必须高于合格线')
    return
  }
  settingSaving.value = true
  try {
    await saveQualitySetting({ ...settingForm, rules: stringifyQualityRules(settingRules.value) })
    rules.value = cloneQualityRules(settingRules.value)
    message.success('质检设置已保存')
    settingVisible.value = false
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    settingSaving.value = false
  }
}

// ── AI 质检：对某一通电话手动打分，走设置里选定的模型 ──
/* ── 质检申诉：坐席不认可评分可发起，质检主管复核；通过时可改判总分 ── */
const appealVisible = ref(false)
const appealLoading = ref(false)
const appealList = ref<QualityAppeal[]>([])
const appealTotal = ref(0)
const appealPageNum = ref(1)
const appealStatus = ref<number | undefined>(undefined)

const appealColumns = [
  { title: '客户号码', dataIndex: 'phone', width: 120 },
  { title: '分机', dataIndex: 'extension', width: 80 },
  { title: '原总分', key: 'originalScore', width: 76 },
  { title: '修正分', key: 'revisedScore', width: 76 },
  { title: '状态', key: 'status', width: 90 },
  { title: '申诉理由', dataIndex: 'reason', ellipsis: true },
  { title: '复核回复', dataIndex: 'reply', ellipsis: true },
  { title: '复核人', dataIndex: 'reviewer', width: 100 },
  { title: '操作', key: 'action', width: 100 }
]

const appealPagination = computed(() => ({
  current: appealPageNum.value,
  pageSize: 20,
  total: appealTotal.value,
  showSizeChanger: false,
  showTotal: (value: number) => `共 ${value} 条`
}))

/** 手机上只留关键列，避免抽屉内表格被迫横向滑动才看得到状态与复核入口 */
const appealTableColumns = computed(() => {
  if (!isMobile.value) return appealColumns
  const keep = new Set(['phone', 'originalScore', 'status', 'action'])
  return appealColumns.filter((col) => keep.has(String(col.key ?? col.dataIndex)))
})

const appealFormVisible = ref(false)
const appealSubmitting = ref(false)
const appealTarget = ref<QualityInspect | null>(null)
const appealReason = ref('')

const reviewVisible = ref(false)
const reviewSubmitting = ref(false)
const reviewCurrent = ref<QualityAppeal | null>(null)
const reviewPass = ref(true)
const reviewReply = ref('')
const reviewScore = ref<number | undefined>(undefined)

function appealStatusLabel(value?: number) {
  return QUALITY_APPEAL_STATUS_LABELS[Number(value)] ?? '—'
}

function appealStatusColor(value?: number) {
  return QUALITY_APPEAL_STATUS_COLORS[Number(value)] ?? 'default'
}

async function openAppealPanel() {
  appealVisible.value = true
  await loadAppeals()
}

async function loadAppeals() {
  appealLoading.value = true
  try {
    const res = await pageQualityAppeal({
      status: appealStatus.value,
      pageNum: appealPageNum.value,
      pageSize: 20
    })
    appealList.value = res.data?.list ?? []
    appealTotal.value = res.data?.total ?? 0
  } catch (e) {
    appealList.value = []
    appealTotal.value = 0
    message.error(getErrorMessage(e))
  } finally {
    appealLoading.value = false
  }
}

function onAppealTableChange(page: { current?: number }) {
  appealPageNum.value = page.current ?? 1
  loadAppeals()
}

function onAppealStatusChange() {
  appealPageNum.value = 1
  loadAppeals()
}

function openAppealForm(record: QualityInspect) {
  appealTarget.value = record
  appealReason.value = ''
  appealFormVisible.value = true
}

async function submitAppeal() {
  if (!appealReason.value.trim()) {
    message.warning('请填写申诉理由')
    return
  }
  const targetId = appealTarget.value?.id
  if (!targetId) {
    message.warning('申诉目标记录不存在，请重新选择')
    return
  }
  appealSubmitting.value = true
  try {
    await submitQualityAppeal(targetId, appealReason.value.trim())
    message.success('申诉已提交，等复核结果')
    appealFormVisible.value = false
    // 抽屉开着就同步刷新，坐席能立刻看到自己那条待处理记录
    if (appealVisible.value) {
      await loadAppeals()
    }
    await fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    appealSubmitting.value = false
  }
}

function openReview(row: QualityAppeal) {
  reviewCurrent.value = row
  reviewPass.value = true
  reviewReply.value = ''
  reviewScore.value = row.originalScore
  reviewVisible.value = true
}

async function submitReview() {
  if (!reviewCurrent.value) return
  const pass = reviewPass.value
  if (!pass && !reviewReply.value.trim()) {
    message.warning('驳回时必须给坐席一个说法')
    return
  }
  if (pass && reviewScore.value != null) {
    const score = Number(reviewScore.value)
    if (!Number.isInteger(score) || score < 0 || score > 100) {
      message.warning('修正总分需为 0-100 的整数')
      return
    }
  }
  reviewSubmitting.value = true
  try {
    const reviewer = getUser()?.userName || getUser()?.loginId || ''
    await reviewQualityAppeal(reviewCurrent.value.id, {
      pass,
      reply: reviewReply.value.trim(),
      revisedScore: pass ? (reviewScore.value == null ? undefined : Number(reviewScore.value)) : undefined,
      reviewer
    })
    message.success(pass ? '已通过，按修正分完成改判' : '已驳回并回复坐席')
    reviewVisible.value = false
    await loadAppeals()
    await fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    reviewSubmitting.value = false
  }
}

const autoVisible = ref(false)
const autoLoading = ref(false)
const autoCallId = ref('')

function openAuto() {
  autoCallId.value = ''
  autoVisible.value = true
}

async function submitAuto() {
  const callId = autoCallId.value.trim()
  if (!callId || !/^\d+$/.test(callId)) {
    message.warning('请填写数字形式的通话记录ID')
    return
  }
  autoLoading.value = true
  try {
    const res = await autoInspectQuality(callId)
    message.success(`AI 质检完成：总分 ${res.data?.totalScore ?? 0}`)
    autoVisible.value = false
    fetchList()
    fetchSummary()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    autoLoading.value = false
  }
}

function openCreate() {
  editingId.value = null
  resetForm()
  formVisible.value = true
}

async function openEdit(record: QualityInspect) {
  if (!record.id) return
  editingId.value = record.id
  resetForm()
  formVisible.value = true
  try {
    const res = await getQuality(record.id)
    const detail = res.data
    if (detail) {
      form.callId = String(detail.callId)
      form.scoreService = Number(detail.scoreService ?? 0)
      form.scoreBusiness = Number(detail.scoreBusiness ?? 0)
      form.scoreStandard = Number(detail.scoreStandard ?? 0)
      form.scoreEmotion = Number(detail.scoreEmotion ?? 0)
      form.scoreRecord = Number(detail.scoreRecord ?? 0)
      form.inspector = detail.inspector ?? ''
      form.comment = detail.comment ?? ''
      callSummary.value = {
        id: String(detail.callId),
        phone: detail.phone,
        extension: detail.extension,
        callTime: detail.callTime,
        fileId: detail.fileId
      } as CdrDetail
      if (detail.fileId) {
        const rec = await getCdrRecording(String(detail.callId)).catch(() => null)
        recordingUrl.value = rec?.data?.url ?? ''
      }
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function validateForm() {
  if (!form.callId.trim()) return '请填写通话记录ID'
  if (!/^\d+$/.test(form.callId.trim())) return '通话记录ID 只能是数字'
  for (const dim of scoreRows.value) {
    const value = Number(form[dim.field])
    if (Number.isNaN(value) || value < 0 || value > dim.max) {
      return `「${dim.label}」得分需在 0-${dim.max} 之间`
    }
  }
  return ''
}

async function submit() {
  const error = validateForm()
  if (error) {
    message.warning(error)
    return
  }
  if (!callSummary.value) {
    message.warning('请先点“读取通话”确认这通电话存在')
    return
  }
  formLoading.value = true
  try {
    const payload: QualityInspect = {
      callId: form.callId.trim(),
      scoreService: Number(form.scoreService),
      scoreBusiness: Number(form.scoreBusiness),
      scoreStandard: Number(form.scoreStandard),
      scoreEmotion: Number(form.scoreEmotion),
      scoreRecord: Number(form.scoreRecord),
      inspector: form.inspector.trim(),
      comment: form.comment.trim()
    }
    if (editingId.value) {
      payload.id = editingId.value
      await updateQuality(payload)
      message.success('质检已更新')
    } else {
      await createQuality(payload)
      message.success('质检已提交')
    }
    formVisible.value = false
    fetchList()
    fetchSummary()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: QualityInspect) {
  if (!record.id) return
  confirmAction({
    title: '删除质检记录',
    content: `确认删除通话 ${record.callId} 的质检记录？删除后该通话可重新质检。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeQuality(record.id as Id)
        message.success('质检记录已删除')
        if (list.value.length === 1 && query.pageNum > 1) {
          query.pageNum -= 1
        }
        fetchList()
        fetchSummary()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  fetchList()
  fetchSummary()
  loadRules()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <a-tooltip title="质检按固定五项打分（各 0-20 分）：服务态度、业务准确、沟通规范、情绪控制、信息记录。总分由服务端求和，≥90 优秀、70-89 合格、<70 待改进；一通电话只保留一条有效记录。">
            <a-button type="text" shape="circle" aria-label="质检说明">
              <QuestionCircleOutlined />
            </a-button>
          </a-tooltip>
        </span>
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <FilterOutlined />
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">通话记录ID</span>
            <a-input class="xf-w-110" v-model:value="query.callId" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">分机号</span>
            <a-input class="xf-w-80" v-model:value="query.extension" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">等级</span>
            <a-select class="xf-w-80"
              v-model:value="query.level"
              allow-clear
              placeholder="全部"
              :options="QUALITY_LEVEL_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">质检人</span>
            <a-input class="xf-w-80" v-model:value="query.inspector" allow-clear placeholder="全部" />
          </div>
        </template>
        <a-button type="primary" @click="search">
          <SearchOutlined />
          查询
        </a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button :aria-label="isMobile ? '申诉记录' : undefined" @click="openAppealPanel">
            <span v-if="!isMobile">申诉记录</span>
            <span v-else>申诉</span>
          </a-button>
          <a-button :aria-label="isMobile ? 'AI 质检' : undefined" @click="openAuto">
            <ThunderboltOutlined />
            <span v-if="!isMobile">AI 质检</span>
          </a-button>
          <!-- 设置入口手机端也要有：评分规则、模型、门槛都靠这个弹窗改 -->
          <a-tooltip :title="isMobile ? '' : '质检设置'">
            <a-button aria-label="质检设置" @click="openSetting">
              <SettingOutlined />
            </a-button>
          </a-tooltip>
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建质检' }}
          </a-button>
        </div>
      </div>

      <div class="summary-strip">
        <div class="summary-item">
          <span>累计质检</span>
          <b>{{ summaryLoading ? '…' : summary?.total ?? 0 }}</b>
        </div>
        <div class="summary-item">
          <span>平均总分</span>
          <b>{{ summaryLoading ? '…' : summary?.avgScore ?? 0 }}</b>
        </div>
        <div class="summary-item summary-item--good">
          <span>优秀</span>
          <b>{{ summaryLoading ? '…' : summary?.excellent ?? 0 }}</b>
        </div>
        <div class="summary-item summary-item--warn">
          <span>待改进</span>
          <b>{{ summaryLoading ? '…' : summary?.improve ?? 0 }}</b>
        </div>
        <div class="summary-item summary-item--wide">
          <span>五项均分</span>
          <b class="summary-dims">
            服务 {{ summary?.avgService ?? 0 }} · 业务 {{ summary?.avgBusiness ?? 0 }} · 规范
            {{ summary?.avgStandard ?? 0 }} · 情绪 {{ summary?.avgEmotion ?? 0 }} · 记录
            {{ summary?.avgRecord ?? 0 }}
          </b>
        </div>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'callTime'">
            {{ formatTime(record.callTime) }}
          </template>
          <template v-else-if="column.key === 'totalScore'">
            <b>{{ record.totalScore ?? '—' }}</b>
          </template>
          <template v-else-if="column.key === 'level'">
            <a-tag :color="levelColor(record.level)">{{ levelLabel(record.level) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'source'">
            <a-tag :color="sourceColor(record.source)">{{ sourceLabel(record.source) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'createTime'">
            {{ formatTime(record.createTime) }}
          </template>
          <template v-else-if="column.dataIndex === 'extension'">{{ record.extension || '—' }}</template>
          <template v-else-if="column.key === 'action'">
            <div class="action-cell">
              <a @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="appeal" @click="openAppealForm(record)">申诉</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
              <a class="danger-link" @click="confirmRemove(record)">删除</a>
            </div>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建质检</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">通话 {{ item.callId }}</div>
              <div class="xf-mcard__sub">
                {{ item.phone || '未知号码' }} · 分机 {{ item.extension || '—' }}
              </div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>总分 / 等级</span><b>{{ item.totalScore }} · {{ levelLabel(item.level) }}</b></div>
              <div class="xf-mcard__row"><span>来源</span><b>{{ sourceLabel(item.source) }}</b></div>
              <div class="xf-mcard__row"><span>通话时间</span><b>{{ formatShortTime(item.callTime) }}</b></div>
              <div class="xf-mcard__row"><span>质检人</span><b>{{ item.inspector || '—' }}</b></div>
              <div class="xf-mcard__row"><span>质检时间</span><b>{{ formatShortTime(item.createTime) }}</b></div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="appeal" @click="openAppealForm(item)">申诉</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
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

    <a-modal
      v-model:open="settingVisible"
      title="质检设置"
      :confirm-loading="settingSaving"
      width="720px"
      ok-text="保存"
      @ok="submitSetting"
    >
      <a-spin :spinning="settingLoading">
        <a-form layout="vertical">
          <a-form-item label="挂断后自动质检">
            <a-switch
              :checked="Number(settingForm.enabled) === 1"
              checked-children="开启"
              un-checked-children="关闭"
              @change="toggleEnabled"
            />
            <div class="setting-hint">开启后每通电话挂断即按下面的模型打分；已有记录不重复打。</div>
          </a-form-item>
          <a-form-item label="质检模型">
            <a-select
              v-model:value="settingForm.modelId"
              allow-clear
              show-search
              option-filter-prop="label"
              placeholder="选择用于质检的文本大模型"
              :options="modelOptions.map((item) => ({ label: item.name, value: item.id }))"
            />
            <div class="setting-hint">这里选的是「读对话、写评语」的文本模型，和接电话用的语音模型分开配。</div>
          </a-form-item>
          <a-form-item label="文本来源">
            <a-select v-model:value="settingForm.source" :options="QUALITY_TEXT_SOURCE_OPTIONS" />
            <div class="setting-hint">AI 通话自带逐句对话文本，用 TEXT 即可；人工坐席才需要录音转写。</div>
          </a-form-item>
          <a-form-item label="质检人署名">
            <a-input v-model:value="settingForm.inspector" :maxlength="64" placeholder="默认 AI质检" />
          </a-form-item>
          <a-form-item label="最短通话时长（秒）">
            <a-input-number v-model:value="settingForm.minSeconds" :min="0" :max="3600" class="xf-w-130" />
            <div class="setting-hint">低于这个秒数不自动质检，避免接通即挂断的无效通话刷分。</div>
          </a-form-item>
          <a-form-item label="每日自动抽检">
            <a-switch
              :checked="Number(settingForm.autoSampleEnabled) === 1"
              checked-children="开启"
              un-checked-children="关闭"
              @change="toggleAutoSample"
            />
            <div class="setting-hint">开启后每天凌晨按下面的比例抽昨天的通话自动质检；同一天不会重复抽，不开不影响手动抽检。</div>
          </a-form-item>
          <a-form-item v-if="Number(settingForm.autoSampleEnabled) === 1" label="自动抽检比例（%）">
            <a-input-number v-model:value="settingForm.autoSampleRatio" :min="1" :max="100" :precision="0" class="xf-w-130" />
            <div class="setting-hint">从昨天已接通且未质检的通话里随机抽取的比例。</div>
          </a-form-item>
          <a-form-item label="评分规则">
            <div class="setting-hint">五个维度顺序固定，名字、含义、满分都可以改；AI 提示词按这里自动拼，不用改代码。</div>
            <div class="rule-list">
              <div v-for="dim in settingRules.dimensions" :key="dim.key" class="rule-row">
                <a-input v-model:value="dim.name" :maxlength="12" class="rule-row__name" placeholder="维度名称" />
                <a-input v-model:value="dim.hint" :maxlength="60" class="rule-row__hint" placeholder="评分含义，写进 AI 提示词" />
                <span class="rule-row__unit">满分</span>
                <a-input-number v-model:value="dim.max" :min="1" :max="100" :precision="0" class="rule-row__max" />
              </div>
            </div>
            <div class="rule-level">
              <a-input-number v-model:value="settingRules.excellent" :min="0" :max="100" :precision="0" class="xf-w-100" />
              <span class="rule-level__label">分以上优秀</span>
              <a-input-number v-model:value="settingRules.pass" :min="0" :max="100" :precision="0" class="xf-w-100" />
              <span class="rule-level__label">分以上合格，其余待改进</span>
            </div>
            <div class="setting-hint">
              等级按百分制判：总分 ÷ 维度满分之和（当前 {{ rulesMaxTotal(settingRules) }}）× 100，达到优秀线记优秀、达到合格线记合格，都不到记待改进。
            </div>
          </a-form-item>
          <a-form-item label="评分要求">
            <a-textarea
              v-model:value="settingForm.prompt"
              :rows="5"
              :maxlength="2000"
              placeholder="留空就按上面的评分规则自动拼提示词；只有想自己写一段完整提示词时才填"
            />
            <div class="setting-hint">填了这段就直接整段发给模型，上面的维度名称/满分只用于校验和判级，不再拼进提示词。</div>
          </a-form-item>
        </a-form>
      </a-spin>
    </a-modal>

    <a-modal
      v-model:open="autoVisible"
      title="AI 质检"
      :confirm-loading="autoLoading"
      width="480px"
      ok-text="开始质检"
      @ok="submitAuto"
    >
      <a-form layout="vertical">
        <a-form-item label="通话记录ID" required>
          <a-input v-model:value="autoCallId" placeholder="如 2125927000000000001" />
        </a-form-item>
        <div class="setting-hint">按「质检设置」里选定的模型给这通电话打分，只读已有对话文本，不覆盖人工质检结果。</div>
      </a-form>
    </a-modal>

    <!-- 申诉记录：坐席发起、质检主管复核的闭环列表 -->
    <a-drawer v-model:open="appealVisible" title="质检申诉记录" :width="isMobile ? '100%' : 720" placement="right">
      <div class="toolbar toolbar--drawer">
        <a-select
          v-model:value="appealStatus"
          class="xf-w-150"
          allow-clear
          placeholder="全部状态"
          @change="onAppealStatusChange"
        >
          <a-select-option :value="1">待处理</a-select-option>
          <a-select-option :value="2">已通过</a-select-option>
          <a-select-option :value="3">已驳回</a-select-option>
        </a-select>
        <a-button @click="loadAppeals">
          <ReloadOutlined />
          刷新
        </a-button>
      </div>

      <a-table
        :columns="appealTableColumns"
        :data-source="appealList"
        :loading="appealLoading"
        :pagination="appealPagination"
        row-key="id"
        size="small"
        @change="(p: { current?: number }) => onAppealTableChange(p as { current?: number })"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'originalScore'">{{ (record as QualityAppeal).originalScore ?? '—' }}</template>
          <template v-else-if="column.key === 'revisedScore'">{{ (record as QualityAppeal).revisedScore ?? '—' }}</template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="appealStatusColor((record as QualityAppeal).status)">
              {{ appealStatusLabel((record as QualityAppeal).status) }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'action'">
            <a v-if="(record as QualityAppeal).status === 1" @click="openReview(record as QualityAppeal)">复核</a>
            <span v-else>—</span>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="还没有申诉记录" />
        </template>
      </a-table>
      <div class="setting-hint">一条质检同一时刻最多一条在办申诉；通过后填了修正分会按当前评分规则重算等级。</div>
    </a-drawer>

    <a-modal
      v-model:open="appealFormVisible"
      title="提交质检申诉"
      :confirm-loading="appealSubmitting"
      width="480px"
      ok-text="申诉"
      @ok="submitAppeal"
    >
      <div v-if="appealTarget" class="call-summary">
        <div class="call-summary__row">
          <span>客户号码</span><b>{{ appealTarget.phone || '—' }}</b>
          <span>分机</span><b>{{ appealTarget.extension || '—' }}</b>
          <span>原总分</span><b>{{ appealTarget.totalScore ?? '—' }}</b>
        </div>
      </div>
      <a-form layout="vertical">
        <a-form-item label="申诉理由" required>
          <a-textarea
            v-model:value="appealReason"
            :rows="4"
            :maxlength="500"
            show-count
            placeholder="说明哪一项评分与实际不符、依据是什么"
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="reviewVisible"
      title="复核质检申诉"
      :confirm-loading="reviewSubmitting"
      width="640px"
      :ok-text="reviewPass ? '通过并按修正分改判' : '驳回'"
      @ok="submitReview"
    >
      <div v-if="reviewCurrent" class="call-summary">
        <div class="call-summary__row">
          <span>客户号码</span><b>{{ reviewCurrent.phone || '—' }}</b>
          <span>原总分</span><b>{{ reviewCurrent.originalScore ?? '—' }}</b>
        </div>
        <div class="appeal-reason">{{ reviewCurrent.reason }}</div>
      </div>
      <a-form layout="vertical">
        <a-form-item label="复核结论">
          <a-radio-group v-model:value="reviewPass">
            <a-radio :value="true">通过</a-radio>
            <a-radio :value="false">驳回</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item v-if="reviewPass" label="修正总分">
          <a-input-number v-model:value="reviewScore" :min="0" :max="100" :precision="0" class="xf-w-130" />
          <div class="setting-hint">留空表示只确认采纳、不改原评分；填写则按当前评分规则重算等级。</div>
        </a-form-item>
        <a-form-item :label="reviewPass ? '复核回复（选填）' : '驳回原因'" required>
          <a-textarea
            v-model:value="reviewReply"
            :rows="3"
            :maxlength="500"
            show-count
            :placeholder="reviewPass ? '给坐席一个说明' : '必须说清不采纳的原因'"
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑质检' : '新建质检'"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="14">
            <a-form-item label="通话记录ID" required>
              <a-input
                v-model:value="form.callId"
                :disabled="!!editingId"
                placeholder="如 112355269826000148"
              >
                <template #addonAfter>
                  <a class="read-call" @click="loadCall(form.callId.trim())">
                    {{ callLoading ? '读取中' : '读取通话' }}
                  </a>
                </template>
              </a-input>
            </a-form-item>
          </a-col>
          <a-col :span="10">
            <a-form-item label="质检人">
              <a-input v-model:value="form.inspector" placeholder="默认当前登录人" :maxlength="64" />
            </a-form-item>
          </a-col>
        </a-row>

        <div v-if="callSummary" class="call-summary">
          <div class="call-summary__row">
            <span>客户号码</span><b>{{ callSummary.phone || '—' }}</b>
            <span>分机</span><b>{{ callSummary.extension || '—' }}</b>
            <span>通话时间</span><b>{{ formatTime(callSummary.callTime) }}</b>
          </div>
          <div v-if="recordingUrl" class="call-summary__audio">
            <audio :src="recordingUrl" controls preload="none" />
          </div>
          <div v-else class="call-summary__tip">这通电话没有可用录音地址，仍可凭人工听记打分。</div>
        </div>

        <div class="score-grid">
          <div v-for="dim in scoreRows" :key="dim.field" class="score-item">
            <div class="score-item__label">
              {{ dim.label }}
              <small>{{ dim.hint }}</small>
            </div>
            <a-input-number class="xf-w-full" v-model:value="form[dim.field]" :min="0" :max="dim.max" :step="1" />
          </div>
        </div>

        <div class="score-total">
          总分 <b>{{ totalScore }}</b> / {{ rulesMax }}
          <a-tag :color="QUALITY_LEVEL_COLORS[previewLevel]" class="xf-ml-xs">
            {{ QUALITY_LEVEL_LABELS[previewLevel] }}
          </a-tag>
        </div>

        <a-form-item label="质检意见">
          <a-textarea v-model:value="form.comment" :rows="3" :maxlength="999" placeholder="扣分点、亮点、整改建议" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.summary-strip {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);
}

.summary-item {
  flex: 1 1 150px;
  padding: var(--xf-gap) var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
}

.summary-item span {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.summary-item b {
  font-size: var(--xf-font-lg);
  line-height: 1.2;
  color: var(--xf-text-1);
}

.summary-item--good b {
  color: var(--xf-success);
}

.summary-item--warn b {
  color: var(--xf-warn);
}

.summary-item--wide {
  flex: 2 1 360px;
}

.summary-item--wide .summary-dims {
  font-size: var(--xf-font-sm);
  font-weight: 500;
  color: var(--xf-text-2);
}

.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.read-call {
  cursor: pointer;
}

.call-summary {
  padding: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
}

.call-summary__row {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap-xs) var(--xf-gap-md);
  font-size: var(--xf-font-sm);
}

.call-summary__row b {
  font-weight: 600;
}

.call-summary__audio {
  margin-top: var(--xf-gap);
}

.call-summary__audio audio {
  width: 100%;
}

.call-summary__tip {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

/* 设置项说明：只做弱提示，不抢表单主信息 */
.setting-hint {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

/* 申诉记录抽屉顶部工具行 */
.toolbar--drawer {
  display: flex;
  gap: var(--xf-gap);
  align-items: center;
  margin-bottom: var(--xf-gap);
}

.appeal-reason {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
  line-height: 1.6;
  white-space: pre-wrap;
}

.score-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap);
}

.score-item__label {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: var(--xf-font-sm);
  margin-bottom: var(--xf-gap-xs);
}

.score-item__label small {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.score-total {
  padding: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-primary-tint);
  font-size: var(--xf-font);
}

.score-total b {
  font-size: var(--xf-font-lg);
  color: var(--xf-primary-ink);
}

/* 评分规则编辑：名称 + 含义 + 满分三列，窄屏堆成单列 */
.rule-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap-xs);
}

.rule-row {
  display: grid;
  grid-template-columns: minmax(0, 108px) minmax(0, 1fr) auto minmax(0, 76px);
  gap: var(--xf-gap-xs);
  align-items: center;
}

.rule-row__unit {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.rule-level {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--xf-gap-xs) var(--xf-gap-md);
  margin-top: var(--xf-gap);
}

.rule-level__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

@media (max-width: 900px) {
  .summary-item {
    flex: 1 1 calc(50% - 6px);
  }

  .summary-item--wide {
    flex: 1 1 100%;
  }

  .score-grid {
    grid-template-columns: 1fr;
  }

  .rule-row {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
