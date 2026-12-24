<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, QuestionFilled, Refresh, Search, Setting, Lightning } from '@element-plus/icons-vue'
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
import { xfTagType } from '@/consts/status'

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


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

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

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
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


const appealPagination = computed(() => ({
  current: appealPageNum.value,
  pageSize: 20,
  total: appealTotal.value,

}))

/** 手机上只留关键列，避免抽屉内表格被迫横向滑动才看得到状态与复核入口 */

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

function onAppealTableChange(current = 1){
  appealPageNum.value = current ?? 1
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
          <el-tooltip content="质检按固定五项打分（各 0-20 分）：服务态度、业务准确、沟通规范、情绪控制、信息记录。总分由服务端求和，≥90 优秀、70-89 合格、<70 待改进；一通电话只保留一条有效记录。">
            <el-button type="text" circle aria-label="质检说明">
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
            <span class="xf-field__label">通话记录ID</span>
            <el-input class="xf-w-110" v-model="query.callId" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">分机号</span>
            <el-input class="xf-w-80" v-model="query.extension" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">等级</span>
            <el-select class="xf-w-80"
 v-model="query.level"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in QUALITY_LEVEL_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">质检人</span>
            <el-input class="xf-w-80" v-model="query.inspector" clearable placeholder="全部" />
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
        <div class="toolbar__right">
          <el-button :aria-label="isMobile ? '申诉记录' : undefined" @click="openAppealPanel">
            <span v-if="!isMobile">申诉记录</span>
            <span v-else>申诉</span>
          </el-button>
          <el-button :aria-label="isMobile ? 'AI 质检' : undefined" @click="openAuto">
            <Lightning />
            <span v-if="!isMobile">AI 质检</span>
          </el-button>
          <!-- 设置入口手机端也要有：评分规则、模型、门槛都靠这个弹窗改 -->
          <el-tooltip :content="isMobile ? '' : '质检设置'">
            <el-button aria-label="质检设置" @click="openSetting">
              <Setting />
            </el-button>
          </el-tooltip>
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建质检' }}
          </el-button>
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

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="phone" label="客户号码" width="120">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="extension" label="分机" width="70">
        <template #default="{ row }">
        {{ row.extension || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="总分" width="64">
        <template #default="{ row }">
        <b>{{ row.totalScore ?? '—' }}</b>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="等级" width="84">
        <template #default="{ row }">
        <el-tag :type="xfTagType(levelColor(row.level))">{{ levelLabel(row.level) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="inspector" label="质检人" width="84">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="appeal" @click="openAppealForm(row)">申诉</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="callId" label="通话ID" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="phone" label="客户号码" width="120">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="extension" label="分机" width="70">
        <template #default="{ row }">
        {{ row.extension || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="通话时间" width="150">
        <template #default="{ row }">
        {{ formatTime(row.callTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="总分" width="64">
        <template #default="{ row }">
        <b>{{ row.totalScore ?? '—' }}</b>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="等级" width="84">
        <template #default="{ row }">
        <el-tag :type="xfTagType(levelColor(row.level))">{{ levelLabel(row.level) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="来源" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(sourceColor(row.source))">{{ sourceLabel(row.source) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="inspector" label="质检人" width="84">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="质检时间" width="150">
        <template #default="{ row }">
        {{ formatTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="appeal" @click="openAppealForm(row)">申诉</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建质检</el-button>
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
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="appeal" @click="openAppealForm(item)">申诉</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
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

    <el-dialog
 v-model="settingVisible"
 title="质检设置"
 width="720px"
      
      
    >
      <div class="xf-spin-box"  v-loading="settingLoading">
        <el-form label-position="top">
          <el-form-item label="挂断后自动质检">
            <el-switch
              :model-value="Number(settingForm.enabled) === 1"
 active-text="开启"
 inactive-text="关闭"
              @change="toggleEnabled"
            inline-prompt />
            <div class="setting-hint">开启后每通电话挂断即按下面的模型打分；已有记录不重复打。</div>
          </el-form-item>
          <el-form-item label="质检模型">
            <el-select
 v-model="settingForm.modelId"
 clearable
 filterable
 placeholder="选择用于质检的文本大模型"
              
            >
<el-option v-for="(opt, optIdx) in modelOptions.map((item) => ({ label: item.name, value: item.id }))" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="setting-hint">这里选的是「读对话、写评语」的文本模型，和接电话用的语音模型分开配。</div>
          </el-form-item>
          <el-form-item label="文本来源">
            <el-select v-model="settingForm.source"  >
<el-option v-for="(opt, optIdx) in QUALITY_TEXT_SOURCE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="setting-hint">AI 通话自带逐句对话文本，用 TEXT 即可；人工坐席才需要录音转写。</div>
          </el-form-item>
          <el-form-item label="质检人署名">
            <el-input v-model="settingForm.inspector" :maxlength="64" placeholder="默认 AI质检" />
          </el-form-item>
          <el-form-item label="最短通话时长（秒）">
            <el-input-number v-model="settingForm.minSeconds" :min="0" :max="3600" class="xf-w-130" />
            <div class="setting-hint">低于这个秒数不自动质检，避免接通即挂断的无效通话刷分。</div>
          </el-form-item>
          <el-form-item label="每日自动抽检">
            <el-switch
              :model-value="Number(settingForm.autoSampleEnabled) === 1"
 active-text="开启"
 inactive-text="关闭"
              @change="toggleAutoSample"
            />
            <div class="setting-hint">开启后每天凌晨按下面的比例抽昨天的通话自动质检；同一天不会重复抽，不开不影响手动抽检。</div>
          </el-form-item>
          <el-form-item v-if="Number(settingForm.autoSampleEnabled) === 1" label="自动抽检比例（%）">
            <el-input-number v-model="settingForm.autoSampleRatio" :min="1" :max="100" :precision="0" class="xf-w-130" />
            <div class="setting-hint">从昨天已接通且未质检的通话里随机抽取的比例。</div>
          </el-form-item>
          <el-form-item label="评分规则">
            <div class="setting-hint">五个维度顺序固定，名字、含义、满分都可以改；AI 提示词按这里自动拼，不用改代码。</div>
            <div class="rule-list">
              <div v-for="dim in settingRules.dimensions" :key="dim.key" class="rule-row">
                <el-input v-model="dim.name" :maxlength="12" class="rule-row__name" placeholder="维度名称" />
                <el-input v-model="dim.hint" :maxlength="60" class="rule-row__hint" placeholder="评分含义，写进 AI 提示词" />
                <span class="rule-row__unit">满分</span>
                <el-input-number v-model="dim.max" :min="1" :max="100" :precision="0" class="rule-row__max" />
              </div>
            </div>
            <div class="rule-level">
              <el-input-number v-model="settingRules.excellent" :min="0" :max="100" :precision="0" class="xf-w-100" />
              <span class="rule-level__label">分以上优秀</span>
              <el-input-number v-model="settingRules.pass" :min="0" :max="100" :precision="0" class="xf-w-100" />
              <span class="rule-level__label">分以上合格，其余待改进</span>
            </div>
            <div class="setting-hint">
              等级按百分制判：总分 ÷ 维度满分之和（当前 {{ rulesMaxTotal(settingRules) }}）× 100，达到优秀线记优秀、达到合格线记合格，都不到记待改进。
            </div>
          </el-form-item>
          <el-form-item label="评分要求">
            <el-input type="textarea"
 v-model="settingForm.prompt"
              :rows="5"
              :maxlength="2000"
 placeholder="留空就按上面的评分规则自动拼提示词；只有想自己写一段完整提示词时才填"
            />
            <div class="setting-hint">填了这段就直接整段发给模型，上面的维度名称/满分只用于校验和判级，不再拼进提示词。</div>
          </el-form-item>
        </el-form>
      </div>
    <template #footer>
          <el-button @click="settingVisible = false">取消</el-button>
          <el-button type="primary" :loading="settingSaving" @click="submitSetting">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="autoVisible"
 title=" AI 质检"
 width="480px"
      
      
    >
      <el-form label-position="top">
        <el-form-item label="通话记录ID" required>
          <el-input v-model="autoCallId" placeholder="如 2125927000000000001" />
        </el-form-item>
        <div class="setting-hint">按「质检设置」里选定的模型给这通电话打分，只读已有对话文本，不覆盖人工质检结果。</div>
      </el-form>
    <template #footer>
          <el-button @click="autoVisible = false">取消</el-button>
          <el-button type="primary" :loading="autoLoading" @click="submitAuto">开始质检</el-button>
        </template>
</el-dialog>

    <!-- 申诉记录：坐席发起、质检主管复核的闭环列表 -->
    <el-drawer v-model="appealVisible" title="质检申诉记录" :size="isMobile ? '100%' : 720" placement="right">
      <div class="toolbar toolbar--drawer">
        <el-select
 v-model="appealStatus"
 class="xf-w-150"
 clearable
 placeholder="全部状态"
          @change="onAppealStatusChange"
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
        :data="appealList"
 v-loading="appealLoading"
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
            <el-tag :type="xfTagType(appealStatusColor((row as QualityAppeal).status))">
              {{ appealStatusLabel((row as QualityAppeal).status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-else label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="xfTagType(appealStatusColor((row as QualityAppeal).status))">
              {{ appealStatusLabel((row as QualityAppeal).status) }}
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
      <el-pagination
        :current-page="appealPagination.current"
        :page-size="appealPagination.pageSize"
        :total="appealPagination.total"
 layout="total, prev, pager, next"
        @change="onAppealTableChange"
      />
      <div class="setting-hint">一条质检同一时刻最多一条在办申诉；通过后填了修正分会按当前评分规则重算等级。</div>
    </el-drawer>

    <el-dialog
 v-model="appealFormVisible"
 title="提交质检申诉"
 width="480px"
      
      
    >
      <div v-if="appealTarget" class="call-summary">
        <div class="call-summary__row">
          <span>客户号码</span><b>{{ appealTarget.phone || '—' }}</b>
          <span>分机</span><b>{{ appealTarget.extension || '—' }}</b>
          <span>原总分</span><b>{{ appealTarget.totalScore ?? '—' }}</b>
        </div>
      </div>
      <el-form label-position="top">
        <el-form-item label="申诉理由" required>
          <el-input type="textarea"
 v-model="appealReason"
            :rows="4"
            :maxlength="500"
 show-word-limit
 placeholder="说明哪一项评分与实际不符、依据是什么"
          />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="appealFormVisible = false">取消</el-button>
          <el-button type="primary" :loading="appealSubmitting" @click="submitAppeal">申诉</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="reviewVisible"
 title="        复核质检申诉"
 width="640px"
      
      
    >
      <div v-if="reviewCurrent" class="call-summary">
        <div class="call-summary__row">
          <span>客户号码</span><b>{{ reviewCurrent.phone || '—' }}</b>
          <span>原总分</span><b>{{ reviewCurrent.originalScore ?? '—' }}</b>
        </div>
        <div class="appeal-reason">{{ reviewCurrent.reason }}</div>
      </div>
      <el-form label-position="top">
        <el-form-item label="复核结论">
          <el-radio-group v-model="reviewPass">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="reviewPass" label="修正总分">
          <el-input-number v-model="reviewScore" :min="0" :max="100" :precision="0" class="xf-w-130" />
          <div class="setting-hint">留空表示只确认采纳、不改原评分；填写则按当前评分规则重算等级。</div>
        </el-form-item>
        <el-form-item :label="reviewPass ? '复核回复（选填）' : '驳回原因'" required>
          <el-input type="textarea"
 v-model="reviewReply"
            :rows="3"
            :maxlength="500"
 show-word-limit
            :placeholder="reviewPass ? '给坐席一个说明' : '必须说清不采纳的原因'"
          />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="reviewVisible = false">取消</el-button>
          <el-button type="primary" :loading="reviewSubmitting" @click="submitReview">{{ reviewPass ? '通过并按修正分改判' : '驳回' }}</el-button>
        </template>
    </el-dialog>

    <el-dialog
 v-model="formVisible"
      :title="editingId ? '编辑质检' : '新建质检'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="14">
            <el-form-item label="通话记录ID" required>
              <el-input
 v-model="form.callId"
                :disabled="!!editingId"
 placeholder="如 112355269826000148"
              >
                <template #addonAfter>
                  <a class="read-call" @click="loadCall(form.callId.trim())">
                    {{ callLoading ? '读取中' : '读取通话' }}
                  </a>
                </template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="质检人">
              <el-input v-model="form.inspector" placeholder="默认当前登录人" :maxlength="64" />
            </el-form-item>
          </el-col>
        </el-row>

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
            <el-input-number class="xf-w-full" v-model="form[dim.field]" :min="0" :max="dim.max" :step="1" />
          </div>
        </div>

        <div class="score-total">
          总分 <b>{{ totalScore }}</b> / {{ rulesMax }}
          <el-tag :type="xfTagType(QUALITY_LEVEL_COLORS[previewLevel])" class="xf-ml-xs">
            {{ QUALITY_LEVEL_LABELS[previewLevel] }}
          </el-tag>
        </div>

        <el-form-item label="质检意见">
          <el-input type="textarea" v-model="form.comment" :rows="3" :maxlength="999" placeholder="扣分点、亮点、整改建议" />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less" >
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
