<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  KB_GATE_LOGIC_OPTIONS,
  KB_SEARCH_MODE_LABELS,
  KB_SEARCH_MODE_OPTIONS,
  KB_SOURCE_LABELS,
  KB_SOURCE_OPTIONS,
  KB_TRIGGER_TYPE_LABELS,
  KB_TRIGGER_TYPE_OPTIONS,
  changeKnowledgeEnabled,
  createKnowledge,
  getKnowledge,
  pageKnowledges,
  removeKnowledge,
  testKnowledgeRetrieval,
  updateKnowledge,
  type KbTestResult,
  type KnowledgeDetail,
  type KnowledgePayload,
  type KnowledgeRow,
  type KbSearchConfig,
  type KbTriggerConfig,
  type KbTriggerType
} from '@/apis/knowledge'
import { pageAgents, type AgentRow } from '@/apis/agent'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import XfTagsInput from '@/components/XfTagsInput.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { xfTagType } from '@/consts/status'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
/** 十列固定宽合计 1146，视口要 ≥1420 才放得下，故断点取 1450 */
const { isMobile: isNarrowTable } = useViewport(1450)
/* 手机端筛选默认收起，首屏优先露出知识库列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有知识库" */
const loadError = ref(false)
const list = ref<KnowledgeRow[]>([])
const total = ref(0)
const agents = ref<AgentRow[]>([])
const query = reactive({
  agentId: undefined as Id | undefined,
  name: '',
  source: undefined as number | undefined,
  triggerType: undefined as KbTriggerType | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const agentOptions = computed(() => agents.value.map((item) => ({ label: item.name, value: item.id })))

function agentName(agentId?: Id) {
  if (agentId === undefined || agentId === null) return '—'
  const hit = agents.value.find((item) => String(item.id) === String(agentId))
  return hit?.name ?? String(agentId)
}


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

function sourceLabel(source?: number | string) {
  if (source === undefined || source === '') return '—'
  return KB_SOURCE_LABELS[Number(source)] ?? `来源 ${source}`
}

function triggerLabel(value?: string) {
  if (!value) return '—'
  return KB_TRIGGER_TYPE_LABELS[value] ?? value
}

function searchModeLabel(value?: string) {
  if (!value) return '—'
  return KB_SEARCH_MODE_LABELS[value] ?? value
}

function thresholdText(row: KnowledgeRow) {
  const similarity = row.similarity === undefined || row.similarity === null ? '—' : Number(row.similarity).toFixed(2)
  const top = row.topNumber ?? '—'
  return `${similarity} / ${top}`
}

async function loadAgents() {
  try {
    const res = await pageAgents({ pageNum: 1, pageSize: 100 })
    agents.value = res.data?.list ?? []
  } catch (e) {
    agents.value = []
  }
}

const hasFilter = computed(
  () =>
    Boolean(query.name.trim()) ||
    query.agentId !== undefined ||
    query.source !== undefined ||
    query.triggerType !== undefined ||
    query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '知识库列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有知识库，换个条件再试'
      : '还没有知识库，先建一份领域知识再接进智能体'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageKnowledges({
      ...query,
      name: query.name.trim() || undefined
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

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.agentId = undefined
  query.name = ''
  query.source = undefined
  query.triggerType = undefined
  query.enabled = undefined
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
const editingId = ref<Id | null>(null)
const form = reactive({
  agentId: undefined as Id | undefined,
  name: '',
  code: '',
  description: '',
  triggerType: 'interceptor' as KbTriggerType,
  source: 1 as number,
  searchMode: 'hybrid' as string,
  similarity: 0.5,
  topNumber: 5,
  enabled: true,
  gateLogic: 'OR',
  keywords: [] as string[],
  questionMarkers: [] as string[],
  stopwords: [] as string[],
  excludePatterns: [] as string[],
  minLength: 2 as number | undefined,
  turnMin: undefined as number | undefined,
  turnMax: undefined as number | undefined,
  workspaceId: 'default',
  knowledgeId: '',
  systemKbId: '',
  url: '',
  method: 'POST',
  queryParamName: 'query',
  resultPath: '',
  titleField: 'title',
  contentField: 'content',
  scoreField: 'score',
  timeoutMs: 3000 as number | undefined,
  headersText: '',
  extraBodyText: ''
})

const isInterceptor = computed(() => form.triggerType === 'interceptor')
const isMaxKB = computed(() => form.source === 1)
const isCustom = computed(() => form.source === 99)
const isSystem = computed(() => form.source === 0)

function resetForm() {
  form.agentId = undefined
  form.name = ''
  form.code = ''
  form.description = ''
  form.triggerType = 'interceptor'
  form.source = 1
  form.searchMode = 'hybrid'
  form.similarity = 0.5
  form.topNumber = 5
  form.enabled = true
  form.gateLogic = 'OR'
  form.keywords = []
  form.questionMarkers = []
  form.stopwords = []
  form.excludePatterns = []
  form.minLength = 2
  form.turnMin = undefined
  form.turnMax = undefined
  form.workspaceId = 'default'
  form.knowledgeId = ''
  form.systemKbId = ''
  form.url = ''
  form.method = 'POST'
  form.queryParamName = 'query'
  form.resultPath = ''
  form.titleField = 'title'
  form.contentField = 'content'
  form.scoreField = 'score'
  form.timeoutMs = 3000
  form.headersText = ''
  form.extraBodyText = ''
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

function applyDetail(detail: KnowledgeDetail) {
  form.agentId = detail.agentId
  form.name = detail.name ?? ''
  form.code = detail.code ?? ''
  form.description = detail.description ?? ''
  form.triggerType = detail.triggerType ?? 'interceptor'
  form.source = Number(detail.source ?? 1)
  form.searchMode = detail.searchMode ?? 'hybrid'
  form.similarity = Number(detail.similarity ?? 0.5)
  form.topNumber = Number(detail.topNumber ?? 5)
  form.enabled = detail.enabled ?? true

  const trigger = detail.triggerConfig
  if (trigger) {
    form.gateLogic = trigger.logic ?? 'OR'
    form.keywords = trigger.keywords ?? []
    form.questionMarkers = trigger.questionMarkers ?? []
    form.stopwords = trigger.stopwords ?? []
    form.excludePatterns = trigger.excludePatterns ?? []
    form.minLength = trigger.minLength
    form.turnMin = trigger.turnMin
    form.turnMax = trigger.turnMax
  }

  const search = detail.searchConfig
  if (search) {
    form.workspaceId = search.workspaceId ?? 'default'
    form.knowledgeId = search.knowledgeId ?? ''
    form.systemKbId = search.systemKbId ?? ''
    form.url = search.url ?? ''
    form.method = search.method ?? 'POST'
    form.queryParamName = search.queryParamName ?? 'query'
    form.resultPath = search.resultPath ?? ''
    form.titleField = search.titleField ?? 'title'
    form.contentField = search.contentField ?? 'content'
    form.scoreField = search.scoreField ?? 'score'
    form.timeoutMs = search.timeoutMs ?? 3000
    form.headersText = search.headers ? JSON.stringify(search.headers, null, 2) : ''
    form.extraBodyText = search.extraBody ? JSON.stringify(search.extraBody, null, 2) : ''
  }
}

async function openEdit(record: KnowledgeRow) {
  if (record.id === undefined) return
  editingId.value = record.id
  resetFieldErrors()
  resetForm()
  formVisible.value = true
  try {
    const res = await getKnowledge(record.id)
    if (res.data) applyDetail(res.data)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function parseJson(text: string, label: string): { value?: unknown; error?: string } {
  if (!text.trim()) return {}
  try {
    return { value: JSON.parse(text) }
  } catch (e) {
    return { error: `${label}不是合法 JSON` }
  }
}

function validateForm(): boolean {
  if (!form.agentId) return failField('agentId', '请选择所属智能体')
  if (!form.name.trim()) return failField('name', '请填写知识库名称')
  if (!form.description.trim()) {
    return failField('description', '请填写知识库描述（工具调用时模型靠它判断何时检索）')
  }
  if (form.triggerType === 'function') {
    if (!form.code.trim()) return failField('code', '工具调用方式必须填写知识库编码')
    if (!/^[a-z][a-z0-9_]{0,63}$/.test(form.code.trim())) {
      return failField('code', '知识库编码只能用蛇形命名，如 kb_refund')
    }
  } else if (form.code.trim() && !/^[a-z][a-z0-9_]{0,63}$/.test(form.code.trim())) {
    return failField('code', '知识库编码只能用蛇形命名，如 kb_refund')
  }
  if (form.triggerType === 'interceptor' && !form.keywords.length && !form.questionMarkers.length) {
    return failField('keywords', '门控规则至少填一条领域关键词或疑问词，否则永远不命中')
  }
  if (form.source === 1 && !form.knowledgeId.trim()) {
    return failField('knowledgeId', 'MaxKB 来源需要填写知识库 UUID')
  }
  if (form.source === 99 && !form.url.trim()) {
    return failField('url', '自定义来源需要填写检索接口地址')
  }
  if (form.similarity === undefined || form.similarity < 0 || form.similarity > 2) {
    return failField('similarity', '检索阈值需在 0-2 之间')
  }
  if (!form.topNumber || form.topNumber < 1 || form.topNumber > 20) {
    return failField('topNumber', '检索片段数需在 1-20 之间')
  }
  return false
}

function buildSearchConfig(): KbSearchConfig | null {
  if (isSystem.value) {
    return form.systemKbId.trim() ? { systemKbId: form.systemKbId.trim() } : null
  }
  if (isMaxKB.value) {
    return {
      workspaceId: form.workspaceId.trim() || 'default',
      knowledgeId: form.knowledgeId.trim()
    }
  }
  const headers = parseJson(form.headersText, '请求头')
  const extraBody = parseJson(form.extraBodyText, '附加请求体')
  if (headers.error || extraBody.error) throw new Error(headers.error || extraBody.error)
  return {
    url: form.url.trim(),
    method: form.method,
    queryParamName: form.queryParamName.trim() || 'query',
    resultPath: form.resultPath.trim() || undefined,
    titleField: form.titleField.trim() || 'title',
    contentField: form.contentField.trim() || 'content',
    scoreField: form.scoreField.trim() || 'score',
    timeoutMs: form.timeoutMs,
    headers: (headers.value as Record<string, string>) ?? undefined,
    extraBody: extraBody.value ? JSON.stringify(extraBody.value) : undefined
  }
}

function buildTriggerConfig(): KbTriggerConfig | null {
  if (!isInterceptor.value) return null
  return {
    logic: form.gateLogic,
    keywords: form.keywords.map((item) => item.trim()).filter(Boolean),
    questionMarkers: form.questionMarkers.map((item) => item.trim()).filter(Boolean),
    stopwords: form.stopwords.map((item) => item.trim()).filter(Boolean),
    excludePatterns: form.excludePatterns.map((item) => item.trim()).filter(Boolean),
    minLength: form.minLength,
    turnMin: form.turnMin,
    turnMax: form.turnMax
  }
}

async function submit() {
  resetFieldErrors()
  if (validateForm()) return
  formLoading.value = true
  try {
    const payload: KnowledgePayload = {
      agentId: form.agentId,
      code: form.code.trim() || undefined,
      name: form.name.trim(),
      description: form.description.trim(),
      triggerType: form.triggerType,
      source: form.source,
      searchMode: form.searchMode,
      similarity: Number(form.similarity),
      topNumber: Number(form.topNumber),
      enabled: form.enabled,
      searchConfig: buildSearchConfig(),
      triggerConfig: buildTriggerConfig()
    }
    if (editingId.value !== null) {
      payload.id = editingId.value
      await updateKnowledge(payload)
      message.success('知识库已更新，新会话生效')
    } else {
      await createKnowledge(payload)
      message.success('知识库已创建')
    }
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function toggleEnabled(record: KnowledgeRow, checked: boolean) {
  try {
    await changeKnowledgeEnabled(record.id, checked)
    record.enabled = checked
    message.success(checked ? '已启用，新会话将装配该知识库' : '已停用，新会话不再装配')
  } catch (e) {
    message.error(getErrorMessage(e))
    fetchList()
  }
}

function confirmRemove(record: KnowledgeRow) {
  confirmAction({
    title: '删除知识库',
    content: `确认删除知识库「${record.name}」？删除后该智能体的实时会话将不再携带这份知识。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeKnowledge(record.id)
        message.success('知识库已删除')
        if (list.value.length === 1 && query.pageNum > 1) {
          query.pageNum -= 1
        }
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/** ---------------- 检索试搜 ---------------- */
const retVisible = ref(false)
const retLoading = ref(false)
const retTarget = ref<KnowledgeRow | null>(null)
const retQuery = ref('')
const retTop = ref<number | undefined>(undefined)
const retResult = ref<KbTestResult | null>(null)

function openRetrieve(record: KnowledgeRow) {
  retTarget.value = record
  retQuery.value = ''
  retTop.value = undefined
  retResult.value = null
  retVisible.value = true
}

async function submitRetrieve() {
  if (!retTarget.value) return
  if (!retQuery.value.trim()) {
    message.warning('请填写要检索的问题')
    return
  }
  retLoading.value = true
  try {
    const res = await testKnowledgeRetrieval(retTarget.value.id, {
      query: retQuery.value.trim(),
      topNumber: retTop.value
    })
    retResult.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    retLoading.value = false
  }
}

onMounted(() => {
  loadAgents()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">所属智能体</span>
            <el-select class="xf-w-130"
 v-model="query.agentId"
 clearable
 filterable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in agentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">知识库</span>
            <el-input class="xf-w-120" v-model="query.name" clearable placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">来源</span>
            <el-select class="xf-w-90"
 v-model="query.source"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in KB_SOURCE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">触发通道</span>
            <el-select class="xf-w-100"
 v-model="query.triggerType"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in KB_TRIGGER_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-90"
 v-model="query.enabled"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: '已启用', value: true },
                { label: '已停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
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
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建库' }}
          </el-button>
        </div>
      </div>

      <el-alert
 type="info"
 show-icon
 title="拦截器门控走关键词/疑问词命中，不消耗模型调用；工具调用把知识库包装成模型函数，description 就是模型判断是否检索的依据，写清楚适用场景比写漂亮更重要。"
 class="xf-mb-md"
      />

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="知识库" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="所属智能体" width="100" show-overflow-tooltip>
        <template #default="{ row }">
        {{ agentName(row.agentId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="触发通道" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.triggerType === 'function' ? 'purple' : 'cyan')">
        {{ triggerLabel(row.triggerType) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="检索" width="70">
        <template #default="{ row }">
        {{ searchModeLabel(row.searchMode) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="64">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="180">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="retrieve" @click="openRetrieve(row)">试搜</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="知识库" width="160" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="所属智能体" width="100" show-overflow-tooltip>
        <template #default="{ row }">
        {{ agentName(row.agentId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="code" label="编码" width="120" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="触发通道" width="96">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.triggerType === 'function' ? 'purple' : 'cyan')">
        {{ triggerLabel(row.triggerType) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="来源" width="84">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.source === 1 ? 'blue' : row.source === 99 ? 'geekblue' : 'default')">
        {{ sourceLabel(row.source) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="检索" width="72">
        <template #default="{ row }">
        {{ searchModeLabel(row.searchMode) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="阈值 / 片段" width="100">
        <template #default="{ row }">
        {{ thresholdText(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用" width="64">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="createTime" label="创建时间" width="160">
        <template #default="{ row }">
        {{ formatListTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="190">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="retrieve" @click="openRetrieve(row)">试搜</el-dropdown-item>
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
        <el-button v-else type="primary" @click="openCreate">新建知识库</el-button>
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
              <div class="xf-mcard__title">{{ item.name }}</div>
              <div class="xf-mcard__sub">{{ agentName(item.agentId) }} · {{ item.code || '无编码' }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>触发 / 来源</span><b>{{ triggerLabel(item.triggerType) }} · {{ sourceLabel(item.source) }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>检索方式</span><b>{{ searchModeLabel(item.searchMode) }} · {{ thresholdText(item) }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>启用</span>
                <el-switch
                  :model-value="item.enabled"
 size="small"
                  @change="(checked: boolean) => toggleEnabled(item, checked)"
                />
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="retrieve" @click="openRetrieve(item)">试搜</el-dropdown-item>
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

    <el-drawer
 v-model="formVisible"
      :title="editingId !== null ? '编辑知识库' : '新建知识库'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <div class="section-title">基本信息</div>
        <el-row :gutter="16">
          <el-col :xs="24" :md="12">
            <el-form-item
 label="所属智能体"
 required
              
              :error="fieldHelp('agentId')"
            >
              <el-select
 v-model="form.agentId"
 filterable
 placeholder="选择后保存即挂到该智能体"
                
              >
<el-option v-for="(opt, optIdx) in agentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-form-item
 label="知识库名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" :maxlength="100" placeholder="如 退换货政策" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="24" :md="12">
            <el-form-item
 label="知识库编码"
              :required="form.triggerType === 'function'"
              
              :error="fieldHelp('code')"
            >
              <el-input
 v-model="form.code"
                :maxlength="64"
 placeholder="蛇形命名，如 kb_refund；工具调用时必填"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" inline-prompt />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item
 label="知识库描述"
 required
          
          :error="fieldHelp('description')"
        >
          <el-input type="textarea"
 v-model="form.description"
            :rows="3"
            :maxlength="999"
 placeholder="说明知识范围与适用场景，工具调用时模型靠它判断何时检索"
          />
        </el-form-item>

        <div class="section-title">触发与门控</div>
        <el-form-item label="触发通道" required>
          <el-radio-group v-model="form.triggerType" type="button">
            <el-radio-button v-for="item in KB_TRIGGER_TYPE_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>
        <div v-if="isInterceptor" class="section-body">
          <el-form-item label="门控组合逻辑">
            <el-select class="xf-w-200" v-model="form.gateLogic"  >
<el-option v-for="(opt, optIdx) in KB_GATE_LOGIC_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </el-form-item>
          <el-form-item
 label="领域关键词"
 required
            
            :error="fieldHelp('keywords')"
          >
            <xf-tags-input
              v-model="form.keywords"
              class="xf-w-full"
              placeholder="输入后按逗号或回车添加，如 退换、退款、运费"
            />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="疑问词">
                <xf-tags-input
                  v-model="form.questionMarkers"
                  class="xf-w-full"
                  placeholder="输入后按逗号或回车添加，如 怎么、能不能、多久"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="停用词">
                <xf-tags-input
                  v-model="form.stopwords"
                  class="xf-w-full"
                  placeholder="输入后按逗号或回车添加；出现即不触发，如 你好、谢谢"
                />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="排除正则">
            <xf-tags-input
              v-model="form.excludePatterns"
              class="xf-w-full"
              placeholder="输入后按逗号或回车添加；命中即跳过，如 转人工、投诉"
            />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="最短实质长度">
                <el-input-number class="xf-w-full" v-model="form.minLength" :min="1" :max="50" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="轮次窗口下界">
                <el-input-number class="xf-w-full" v-model="form.turnMin" :min="0" placeholder="可不填" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="轮次窗口上界">
                <el-input-number class="xf-w-full" v-model="form.turnMax" :min="0" placeholder="可不填" />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
        <div v-else class="section-tip">
          工具调用方式不给门控规则：模型会在每轮按 description 自行判断是否调用，门控留空即可。
        </div>

        <div class="section-title">来源与检索配置</div>
        <el-form-item label="知识库来源" required>
          <el-radio-group v-model="form.source">
            <el-radio v-for="item in KB_SOURCE_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>

        <div v-if="isSystem" class="section-body">
          <el-form-item label="系统知识库标识">
            <el-input v-model="form.systemKbId" placeholder="内置知识库标识，可留空" />
          </el-form-item>
        </div>

        <div v-else-if="isMaxKB" class="section-body">
          <el-row :gutter="16">
            <el-col :span="10">
              <el-form-item label="工作空间">
                <el-input v-model="form.workspaceId" placeholder="留空默认 default" />
              </el-form-item>
            </el-col>
            <el-col :span="14">
              <el-form-item
 label="知识库 UUID"
 required
                
                :error="fieldHelp('knowledgeId')"
              >
                <el-input v-model="form.knowledgeId" placeholder="MaxKB 知识库 UUID" />
              </el-form-item>
            </el-col>
          </el-row>
        </div>

        <div v-else class="section-body">
          <el-form-item
 label="检索接口地址"
 required
            
            :error="fieldHelp('url')"
          >
            <el-input v-model="form.url" placeholder="http 或 https 开头，POST 时作为检索入口" />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="请求方式">
                <el-select v-model="form.method"  >
<el-option v-for="(opt, optIdx) in [{ label: 'POST', value: 'POST' }, { label: 'GET', value: 'GET' }]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="问题参数名">
                <el-input v-model="form.queryParamName" placeholder="默认 query" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="超时毫秒">
                <el-input-number class="xf-w-full" v-model="form.timeoutMs" :min="500" :max="10000" :step="500" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="结果路径">
                <el-input v-model="form.resultPath" placeholder="如 data.records，可留空" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="标题字段">
                <el-input v-model="form.titleField" placeholder="默认 title" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="正文字段">
                <el-input v-model="form.contentField" placeholder="默认 content" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="得分字段">
                <el-input v-model="form.scoreField" placeholder="默认 score" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="请求头 JSON">
                <el-input type="textarea" v-model="form.headersText" :rows="2" placeholder="可选，如鉴权头" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="附加请求体 JSON">
                <el-input type="textarea" v-model="form.extraBodyText" :rows="2" placeholder="可选，合并进 POST body" />
              </el-form-item>
            </el-col>
          </el-row>
        </div>

        <div class="section-title">检索参数</div>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="检索方式" required>
              <el-select v-model="form.searchMode"  >
<el-option v-for="(opt, optIdx) in KB_SEARCH_MODE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="相似度阈值"
 required
              
              :error="fieldHelp('similarity')"
            >
              <el-input-number class="xf-w-full" v-model="form.similarity" :min="0" :max="2" :step="0.01" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="返回片段数"
 required
              
              :error="fieldHelp('topNumber')"
            >
              <el-input-number class="xf-w-full" v-model="form.topNumber" :min="1" :max="20" />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="section-tip">阈值低于该值视为未命中，交给模型自答；混合检索综合得分可大于 1，所以上限留到 2。</div>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </div>
      </template>
    </el-drawer>

    <el-dialog
 v-model="retVisible"
      :title="`检索试搜 · ${retTarget?.name ?? ''}`"
 width="640px"
      
      
      
    >
      <div class="section-tip">
        用当前保存的地址、凭证、检索方式现场调用一次，只验证连通性与命中效果，不会改动任何配置。
      </div>
      <el-form label-position="top">
        <el-form-item label="检索问题" required>
          <el-input type="textarea" v-model="retQuery" :rows="3" placeholder="如 你们门店周末几点关门" />
        </el-form-item>
        <el-form-item label="返回片段数（可选，覆盖知识库配置）">
          <el-input-number class="xf-w-220" v-model="retTop" :min="1" :max="20" placeholder="默认用知识库配置" />
        </el-form-item>
      </el-form>

      <template v-if="retResult">
        <el-alert
 v-if="retResult.error"
 type="error"
 show-icon
 title="检索失败"
          :description="retResult.error"
        />
        <template v-else>
          <el-alert
            :type="retResult.hit ? 'success' : 'warning'"
 show-icon
 :title="retResult.hit ? `命中 ${retResult.chunks.length} 个片段` : '未达到阈值，真实通话会交给模型自答'"
          >
            <template>
              <div class="ret-meta">
                来源 {{ retResult.sourceName }} · {{ retResult.searchMode }} · 阈值 {{ retResult.threshold ?? '—' }} ·
                最高分 {{ retResult.bestScore ?? '无' }} · 耗时 {{ retResult.elapsedMs }}ms
                <div v-if="retResult.note">{{ retResult.note }}</div>
              </div>
            </template>
          </el-alert>
          <div v-if="retResult.chunks.length" class="ret-chunks">
            <div v-for="(chunk, index) in retResult.chunks" :key="index" class="ret-chunk">
              <div class="ret-chunk__head">
                <b>{{ chunk.title || `片段 ${index + 1}` }}</b>
                <span v-if="chunk.score !== null && chunk.score !== undefined">score {{ chunk.score }}</span>
              </div>
              <div class="ret-chunk__body">{{ chunk.content || '（无正文）' }}</div>
            </div>
          </div>
        </template>
      </template>
    <template #footer>
          <el-button @click="retVisible = false">关闭</el-button>
          <el-button type="primary" :loading="retLoading" @click="submitRetrieve">开始检索</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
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

.ret-meta {
  font-size: var(--xf-font-xs);
  line-height: 20px;
}

.ret-chunks {
  margin-top: var(--xf-gap);
  max-height: 320px;
  overflow-y: auto;
}

.ret-chunk {
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  padding: var(--xf-gap-xs) var(--xf-gap);
  margin-bottom: var(--xf-gap-xs);
}

.ret-chunk__head {
  display: flex;
  justify-content: space-between;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-1);
}

.ret-chunk__head span {
  color: var(--xf-text-3);
}

.ret-chunk__body {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  line-height: 18px;
  color: var(--xf-text-2);
  white-space: pre-wrap;
}

.section-title {
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
  margin: var(--xf-gap-xs) 0 var(--xf-gap);
}

.section-body {
  padding: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
}

.section-tip {
  margin: 0 0 var(--xf-gap-md);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

@media (max-width: 900px) {
  .section-body {
    padding: var(--xf-gap);
  }
}
</style>
