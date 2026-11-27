<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { PlusOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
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
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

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

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '知识库', dataIndex: 'name', width: 150, ellipsis: true },
        { title: '所属智能体', key: 'agent', width: 100, ellipsis: true },
        { title: '触发通道', key: 'triggerType', width: 90 },
        { title: '检索', key: 'searchMode', width: 70 },
        { title: '启用', key: 'enabled', width: 64 },
        { title: '操作', key: 'action', width: 180 }
      ]
    : [
        { title: '知识库', dataIndex: 'name', width: 160, ellipsis: true },
        { title: '所属智能体', key: 'agent', width: 100, ellipsis: true },
        { title: '编码', dataIndex: 'code', width: 120, ellipsis: true },
        { title: '触发通道', key: 'triggerType', width: 96 },
        { title: '来源', key: 'source', width: 84 },
        { title: '检索', key: 'searchMode', width: 72 },
        { title: '阈值 / 片段', key: 'retrieval', width: 100 },
        { title: '启用', key: 'enabled', width: 64 },
        { title: '创建时间', dataIndex: 'createTime', width: 160 },
        { title: '操作', key: 'action', width: 190 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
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
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">所属智能体</span>
            <a-select class="xf-w-130"
              v-model:value="query.agentId"
              allow-clear
              show-search
              option-filter-prop="label"
              placeholder="全部"
              :options="agentOptions"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">知识库</span>
            <a-input class="xf-w-120" v-model:value="query.name" allow-clear placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">来源</span>
            <a-select class="xf-w-90"
              v-model:value="query.source"
              allow-clear
              placeholder="全部"
              :options="KB_SOURCE_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">触发通道</span>
            <a-select class="xf-w-100"
              v-model:value="query.triggerType"
              allow-clear
              placeholder="全部"
              :options="KB_TRIGGER_TYPE_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-90"
              v-model:value="query.enabled"
              allow-clear
              placeholder="全部"
              :options="[
                { label: '已启用', value: true },
                { label: '已停用', value: false }
              ]"
            />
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
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建库' }}
          </a-button>
        </div>
      </div>

      <a-alert
        type="info"
        show-icon
        message="拦截器门控走关键词/疑问词命中，不消耗模型调用；工具调用把知识库包装成模型函数，description 就是模型判断是否检索的依据，写清楚适用场景比写漂亮更重要。"
        class="xf-mb-md"
      />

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
          <template v-if="column.key === 'agent'">{{ agentName(record.agentId) }}</template>
          <template v-else-if="column.key === 'triggerType'">
            <a-tag :color="record.triggerType === 'function' ? 'purple' : 'cyan'">
              {{ triggerLabel(record.triggerType) }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'source'">
            <a-tag :color="record.source === 1 ? 'blue' : record.source === 99 ? 'geekblue' : 'default'">
              {{ sourceLabel(record.source) }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'searchMode'">{{ searchModeLabel(record.searchMode) }}</template>
          <template v-else-if="column.key === 'retrieval'">{{ thresholdText(record) }}</template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch :checked="record.enabled" size="small" @change="(checked: boolean) => toggleEnabled(record, checked)" />
          </template>
          <template v-else-if="column.dataIndex === 'createTime'">
            {{ formatListTime(record.createTime) }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="retrieve" @click="openRetrieve(record)">试搜</a-menu-item>
                    <a-menu-item key="remove" @click="confirmRemove(record)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建知识库</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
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
                <a-switch
                  :checked="item.enabled"
                  size="small"
                  @change="(checked: boolean) => toggleEnabled(item, checked)"
                />
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" @click="openEdit(item)">编辑</a-button>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a-button size="small">更多</a-button>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="retrieve" @click="openRetrieve(item)">试搜</a-menu-item>
                    <a-menu-item key="remove" @click="confirmRemove(item)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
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

    <a-drawer
      v-model:open="formVisible"
      :title="editingId !== null ? '编辑知识库' : '新建知识库'"
      :width="isMobile ? '100%' : 720"
      destroy-on-close
    >
      <a-form layout="vertical">
        <div class="section-title">基本信息</div>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="所属智能体"
              required
              :validate-status="fieldStatus('agentId')"
              :help="fieldHelp('agentId')"
            >
              <a-select
                v-model:value="form.agentId"
                show-search
                option-filter-prop="label"
                placeholder="选择后保存即挂到该智能体"
                :options="agentOptions"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="知识库名称"
              required
              :validate-status="fieldStatus('name')"
              :help="fieldHelp('name')"
            >
              <a-input v-model:value="form.name" :maxlength="100" placeholder="如 退换货政策" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="知识库编码"
              :required="form.triggerType === 'function'"
              :validate-status="fieldStatus('code')"
              :help="fieldHelp('code')"
            >
              <a-input
                v-model:value="form.code"
                :maxlength="64"
                placeholder="蛇形命名，如 kb_refund；工具调用时必填"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" checked-children="启用" un-checked-children="停用" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item
          label="知识库描述"
          required
          :validate-status="fieldStatus('description')"
          :help="fieldHelp('description')"
        >
          <a-textarea
            v-model:value="form.description"
            :rows="3"
            :maxlength="999"
            placeholder="说明知识范围与适用场景，工具调用时模型靠它判断何时检索"
          />
        </a-form-item>

        <div class="section-title">触发与门控</div>
        <a-form-item label="触发通道" required>
          <a-radio-group v-model:value="form.triggerType" button-style="solid">
            <a-radio-button v-for="item in KB_TRIGGER_TYPE_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </a-radio-button>
          </a-radio-group>
        </a-form-item>
        <div v-if="isInterceptor" class="section-body">
          <a-form-item label="门控组合逻辑">
            <a-select class="xf-w-200" v-model:value="form.gateLogic" :options="KB_GATE_LOGIC_OPTIONS" />
          </a-form-item>
          <a-form-item
            label="领域关键词"
            required
            :validate-status="fieldStatus('keywords')"
            :help="fieldHelp('keywords')"
          >
            <a-select class="xf-w-full"
              v-model:value="form.keywords"
              mode="tags"
              placeholder="输入后回车，如 退换、退款、运费"
              :token-separators="[',', '，']"

            />
          </a-form-item>
          <a-row :gutter="16">
            <a-col :span="12">
              <a-form-item label="疑问词">
                <a-select class="xf-w-full"
                  v-model:value="form.questionMarkers"
                  mode="tags"
                  placeholder="如 怎么、能不能、多久"
                  :token-separators="[',', '，']"

                />
              </a-form-item>
            </a-col>
            <a-col :span="12">
              <a-form-item label="停用词">
                <a-select class="xf-w-full"
                  v-model:value="form.stopwords"
                  mode="tags"
                  placeholder="出现即不触发，如 你好、谢谢"
                  :token-separators="[',', '，']"

                />
              </a-form-item>
            </a-col>
          </a-row>
          <a-form-item label="排除正则">
            <a-select class="xf-w-full"
              v-model:value="form.excludePatterns"
              mode="tags"
              placeholder="命中即跳过，如 转人工、投诉"
              :token-separators="[',', '，']"

            />
          </a-form-item>
          <a-row :gutter="16">
            <a-col :span="8">
              <a-form-item label="最短实质长度">
                <a-input-number class="xf-w-full" v-model:value="form.minLength" :min="1" :max="50" />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="轮次窗口下界">
                <a-input-number class="xf-w-full" v-model:value="form.turnMin" :min="0" placeholder="可不填" />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="轮次窗口上界">
                <a-input-number class="xf-w-full" v-model:value="form.turnMax" :min="0" placeholder="可不填" />
              </a-form-item>
            </a-col>
          </a-row>
        </div>
        <div v-else class="section-tip">
          工具调用方式不给门控规则：模型会在每轮按 description 自行判断是否调用，门控留空即可。
        </div>

        <div class="section-title">来源与检索配置</div>
        <a-form-item label="知识库来源" required>
          <a-radio-group v-model:value="form.source">
            <a-radio v-for="item in KB_SOURCE_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </a-radio>
          </a-radio-group>
        </a-form-item>

        <div v-if="isSystem" class="section-body">
          <a-form-item label="系统知识库标识">
            <a-input v-model:value="form.systemKbId" placeholder="内置知识库标识，可留空" />
          </a-form-item>
        </div>

        <div v-else-if="isMaxKB" class="section-body">
          <a-row :gutter="16">
            <a-col :span="10">
              <a-form-item label="工作空间">
                <a-input v-model:value="form.workspaceId" placeholder="留空默认 default" />
              </a-form-item>
            </a-col>
            <a-col :span="14">
              <a-form-item
                label="知识库 UUID"
                required
                :validate-status="fieldStatus('knowledgeId')"
                :help="fieldHelp('knowledgeId')"
              >
                <a-input v-model:value="form.knowledgeId" placeholder="MaxKB 知识库 UUID" />
              </a-form-item>
            </a-col>
          </a-row>
        </div>

        <div v-else class="section-body">
          <a-form-item
            label="检索接口地址"
            required
            :validate-status="fieldStatus('url')"
            :help="fieldHelp('url')"
          >
            <a-input v-model:value="form.url" placeholder="http 或 https 开头，POST 时作为检索入口" />
          </a-form-item>
          <a-row :gutter="16">
            <a-col :span="8">
              <a-form-item label="请求方式">
                <a-select v-model:value="form.method" :options="[{ label: 'POST', value: 'POST' }, { label: 'GET', value: 'GET' }]" />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="问题参数名">
                <a-input v-model:value="form.queryParamName" placeholder="默认 query" />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="超时毫秒">
                <a-input-number class="xf-w-full" v-model:value="form.timeoutMs" :min="500" :max="10000" :step="500" />
              </a-form-item>
            </a-col>
          </a-row>
          <a-row :gutter="16">
            <a-col :span="8">
              <a-form-item label="结果路径">
                <a-input v-model:value="form.resultPath" placeholder="如 data.records，可留空" />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="标题字段">
                <a-input v-model:value="form.titleField" placeholder="默认 title" />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="正文字段">
                <a-input v-model:value="form.contentField" placeholder="默认 content" />
              </a-form-item>
            </a-col>
          </a-row>
          <a-row :gutter="16">
            <a-col :span="8">
              <a-form-item label="得分字段">
                <a-input v-model:value="form.scoreField" placeholder="默认 score" />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="请求头 JSON">
                <a-textarea v-model:value="form.headersText" :rows="2" placeholder="可选，如鉴权头" />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="附加请求体 JSON">
                <a-textarea v-model:value="form.extraBodyText" :rows="2" placeholder="可选，合并进 POST body" />
              </a-form-item>
            </a-col>
          </a-row>
        </div>

        <div class="section-title">检索参数</div>
        <a-row :gutter="16">
          <a-col :span="8">
            <a-form-item label="检索方式" required>
              <a-select v-model:value="form.searchMode" :options="KB_SEARCH_MODE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item
              label="相似度阈值"
              required
              :validate-status="fieldStatus('similarity')"
              :help="fieldHelp('similarity')"
            >
              <a-input-number class="xf-w-full" v-model:value="form.similarity" :min="0" :max="2" :step="0.01" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item
              label="返回片段数"
              required
              :validate-status="fieldStatus('topNumber')"
              :help="fieldHelp('topNumber')"
            >
              <a-input-number class="xf-w-full" v-model:value="form.topNumber" :min="1" :max="20" />
            </a-form-item>
          </a-col>
        </a-row>
        <div class="section-tip">阈值低于该值视为未命中，交给模型自答；混合检索综合得分可大于 1，所以上限留到 2。</div>
      </a-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <a-button @click="formVisible = false">取消</a-button>
          <a-button type="primary" :loading="formLoading" @click="submit">保存</a-button>
        </div>
      </template>
    </a-drawer>

    <a-modal
      v-model:open="retVisible"
      :title="`检索试搜 · ${retTarget?.name ?? ''}`"
      :confirm-loading="retLoading"
      width="640px"
      ok-text="开始检索"
      cancel-text="关闭"
      @ok="submitRetrieve"
    >
      <div class="section-tip">
        用当前保存的地址、凭证、检索方式现场调用一次，只验证连通性与命中效果，不会改动任何配置。
      </div>
      <a-form layout="vertical">
        <a-form-item label="检索问题" required>
          <a-textarea v-model:value="retQuery" :rows="3" placeholder="如 你们门店周末几点关门" />
        </a-form-item>
        <a-form-item label="返回片段数（可选，覆盖知识库配置）">
          <a-input-number class="xf-w-220" v-model:value="retTop" :min="1" :max="20" placeholder="默认用知识库配置" />
        </a-form-item>
      </a-form>

      <template v-if="retResult">
        <a-alert
          v-if="retResult.error"
          type="error"
          show-icon
          message="检索失败"
          :description="retResult.error"
        />
        <template v-else>
          <a-alert
            :type="retResult.hit ? 'success' : 'warning'"
            show-icon
            :message="retResult.hit ? `命中 ${retResult.chunks.length} 个片段` : '未达到阈值，真实通话会交给模型自答'"
          >
            <template #description>
              <div class="ret-meta">
                来源 {{ retResult.sourceName }} · {{ retResult.searchMode }} · 阈值 {{ retResult.threshold ?? '—' }} ·
                最高分 {{ retResult.bestScore ?? '无' }} · 耗时 {{ retResult.elapsedMs }}ms
                <div v-if="retResult.note">{{ retResult.note }}</div>
              </div>
            </template>
          </a-alert>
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
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger, #dc2626);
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
  border: 1px solid #e5e7eb;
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
  padding-left: var(--xf-gap-xs);
  border-left: 3px solid #2563eb;
}

.section-body {
  padding: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap);
  border: 1px solid #eef0f4;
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

  .section-body :deep(.ant-col) {
    max-width: 100%;
    flex: 0 0 100%;
  }
}
</style>
