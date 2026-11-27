<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { PlusOutlined, ReloadOutlined } from '@ant-design/icons-vue'
import {
  changeAgentStatus,
  createAgent,
  getAgent,
  listAgentModels,
  listAgentVoices,
  pageAgents,
  removeAgent,
  updateAgent,
  type AgentDetail,
  type AgentModelOption,
  type AgentPayload,
  type AgentRow,
  type AgentVoiceOption
} from '@/apis/agent'
import { getAiStatus } from '@/apis/model'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const loading = ref(false)
/** 接口失败不当作"还没有智能体" */
const loadError = ref(false)
const list = ref<AgentRow[]>([])
const total = ref(0)
const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「模型/音色」，剩下的各列够单行 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出智能体列表 */
const filtersOpen = ref(false)
const models = ref<AgentModelOption[]>([])
const voices = ref<AgentVoiceOption[]>([])
/** 后端是否装载了大模型客户端；false 时页面给配置引导，而不是让用户以为是功能坏了 */
const aiConfigured = ref(true)

const query = reactive({
  name: '',
  provider: '',
  status: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '智能体名称', dataIndex: 'name', width: 130, ellipsis: true },
        { title: '厂商', dataIndex: 'provider', width: 90 },
        { title: '状态', key: 'status', width: 80 },
        { title: '创建时间', dataIndex: 'createTime', width: 120 },
        { title: '操作', key: 'action', width: 190 }
      ]
    : [
        { title: '智能体名称', dataIndex: 'name', width: 140, ellipsis: true },
        { title: '厂商', dataIndex: 'provider', width: 100 },
        { title: '模型', dataIndex: 'model', width: 210, ellipsis: true },
        { title: '音色', dataIndex: 'voice', width: 100 },
        { title: '状态', key: 'status' },
        { title: '创建时间', dataIndex: 'createTime', width: 150 },
        { title: '操作', key: 'action', width: 200 }
      ]
)

const providerOptions = computed(() =>
  Array.from(new Set(models.value.map((item) => item.provider).filter(Boolean))).map((provider) => ({
    label: provider,
    value: provider
  }))
)

const voiceOptions = computed(() =>
  voices.value
    .filter((item) => item.voiceId)
    .map((item) => ({
      label: item.name,
      value: item.voiceId as string
    }))
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasFilter = computed(
  () => Boolean(query.name.trim()) || Boolean(query.provider.trim()) || query.status !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '智能体列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有智能体，换个条件再试'
      : '还没有智能体，一个智能体对应一条接听策略'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageAgents({ ...query })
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

async function loadModels() {
  try {
    const res = await listAgentModels()
    models.value = res.data ?? []
  } catch (e) {
    models.value = []
    message.error(getErrorMessage(e))
  }
}

async function loadVoices(modelId?: string) {
  if (!modelId) {
    voices.value = []
    return
  }
  try {
    const res = await listAgentVoices(modelId)
    voices.value = res.data ?? []
  } catch (e) {
    voices.value = []
    message.error(getErrorMessage(e))
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.provider = ''
  query.status = undefined
  query.pageNum = 1
  fetchList()
}

function handleTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<string | null>(null)
const modelParamsText = ref('')

const form = reactive({
  name: '',
  provider: '',
  modelId: '',
  description: '',
  voice: undefined as string | undefined,
  greeting: '',
  instructions: '',
  turnDetectionThreshold: 0.5 as number | null,
  silenceDurationMs: 800 as number | null,
  idleTimeoutMs: null as number | null,
  idleHangupCount: null as number | null,
  idleHangupText: '',
  status: false
})

function resetForm() {
  Object.assign(form, {
    name: '',
    provider: '',
    modelId: '',
    description: '',
    voice: undefined,
    greeting: '',
    instructions: '',
    turnDetectionThreshold: 0.5,
    silenceDurationMs: 800,
    idleTimeoutMs: null,
    idleHangupCount: null,
    idleHangupText: '',
    status: false
  })
  modelParamsText.value = ''
  voices.value = []
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

async function openEdit(record: AgentRow) {
  if (!record.id) return
  formLoading.value = true
  try {
    const res = await getAgent(record.id)
    const detail = res.data
    if (!detail) return
    editingId.value = detail.id
    Object.assign(form, {
      name: detail.name ?? '',
      provider: detail.provider ?? '',
      modelId: detail.modelId,
      description: detail.description ?? '',
      voice: detail.voice ?? undefined,
      greeting: detail.greeting ?? '',
      instructions: detail.instructions ?? '',
      turnDetectionThreshold: detail.turnDetectionThreshold ?? 0.5,
      silenceDurationMs: detail.silenceDurationMs ?? 800,
      idleTimeoutMs: detail.idleTimeoutMs ?? null,
      idleHangupCount: detail.idleHangupCount ?? null,
      idleHangupText: detail.idleHangupText ?? '',
      status: detail.status === true
    })
    modelParamsText.value =
      detail.modelParams && Object.keys(detail.modelParams).length
        ? JSON.stringify(detail.modelParams, null, 2)
        : ''
    await loadVoices(detail.modelId)
    resetFieldErrors()
    formVisible.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function handleModelChange(modelId: string) {
  const model = models.value.find((item) => item.id === modelId)
  form.provider = model?.provider ?? ''
  form.voice = undefined
  await loadVoices(modelId)
}

function buildPayload(): AgentPayload | null {
  if (!form.name.trim()) {
    failField('name', '智能体名称不能为空')
    return null
  }
  if (form.name.trim().length > 30) {
    failField('name', '智能体名称不能超过 30 个字符')
    return null
  }
  if (!form.modelId) {
    failField('modelId', '请选择智能体模型')
    return null
  }
  if (!form.provider) {
    failField('modelId', '所选模型没有厂商信息，请重新选择模型')
    return null
  }
  if (form.instructions.length > 20000) {
    failField('instructions', '系统提示词不能超过 20000 个字符')
    return null
  }
  if (form.idleHangupCount && form.idleTimeoutMs === null) {
    failField('idleTimeoutMs', '设置静默挂机次数前，请先设置静默引导超时')
    return null
  }

  let modelParams: Record<string, unknown> | null = null
  const text = modelParamsText.value.trim()
  if (text) {
    try {
      const parsed = JSON.parse(text) as unknown
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        failField('modelParamsText', '模型参数必须是 JSON 对象，例如 {"turnDetectionType":"server_vad"}')
        return null
      }
      modelParams = parsed as Record<string, unknown>
    } catch {
      failField('modelParamsText', '模型参数不是合法 JSON，请检查格式')
      return null
    }
  }

  return {
    id: editingId.value ?? undefined,
    name: form.name.trim(),
    provider: form.provider,
    modelId: form.modelId,
    description: form.description.trim() || undefined,
    voice: form.voice || undefined,
    greeting: form.greeting.trim() || undefined,
    instructions: form.instructions.trim() || undefined,
    turnDetectionThreshold: form.turnDetectionThreshold ?? 0.5,
    silenceDurationMs: form.silenceDurationMs ?? 800,
    idleTimeoutMs: form.idleTimeoutMs,
    idleHangupCount: form.idleHangupCount,
    idleHangupText: form.idleHangupText.trim() || undefined,
    modelParams,
    status: form.status
  }
}

async function submitForm() {
  const payload = buildPayload()
  if (!payload) return
  resetFieldErrors()
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateAgent(payload)
    } else {
      await createAgent(payload)
    }
    message.success(editingId.value ? '已更新，下次呼叫生效' : '已新增')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: AgentRow) {
  confirmAction({
    title: '删除智能体',
    okText: '删除',
    content: `确认删除「${record.name}」？该智能体下的技能与知识库配置会一并删除。`,
    okType: 'danger',
    onOk: async () => {
      if (!record.id) return
      try {
        await removeAgent(record.id)
        message.success('已删除')
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function confirmToggleStatus(record: AgentRow) {
  const next = !record.status
  confirmAction({
    title: next ? '启用智能体' : '停用智能体',
    content: next
      ? `启用后新的呼入会重新分配「${record.name}」。`
      : `停用后新呼入不再分配「${record.name}」，正在进行的会话不受影响。`,
    okText: next ? '启用' : '停用',
    okType: next ? 'primary' : 'danger',
    onOk: () => toggleStatus(record, next)
  })
}

async function toggleStatus(record: AgentRow, status: boolean) {
  if (!record.id) return
  try {
    const res = await changeAgentStatus(record.id, status)
    if (res.data === false) {
      message.warning('状态未变更')
      return
    }
    record.status = status
    message.success(status ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

/* ---------------------------- 配置详情 ---------------------------- */
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<AgentDetail | null>(null)

async function openDetail(record: AgentRow) {
  if (!record.id) return
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    const res = await getAgent(record.id)
    detail.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    detailLoading.value = false
  }
}

function prettyParams(params?: Record<string, unknown> | null) {
  if (!params || !Object.keys(params).length) return '—'
  return JSON.stringify(params, null, 2)
}

async function loadAiStatus() {
  try {
    const res = await getAiStatus()
    aiConfigured.value = res.data?.configured !== false
  } catch {
    // 状态接口异常不影响页面主流程，按「已配置」处理，避免误报
    aiConfigured.value = true
  }
}

onMounted(() => {
  loadAiStatus()
  loadModels()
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
            <span class="xf-field__label">智能体</span>
            <a-input class="xf-w-180" v-model:value="query.name" allow-clear placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">厂商</span>
            <a-select class="xf-w-150"
              v-model:value="query.provider"
              allow-clear
              placeholder="全部"
              :options="providerOptions"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-120"
              v-model:value="query.status"
              allow-clear
              placeholder="全部"
              :options="[
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]"
            />
          </div>
        </template>
        <a-button type="primary" @click="search">查询</a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建智能体' }}
          </a-button>
        </div>
      </div>

      <a-alert
        v-if="!aiConfigured"
        class="model-alert"
        type="info"
        show-icon
        message="当前部署未接入大模型，AI 节点走规则兜底"
        description="话务、坐席、工单、话单、报表全部照常运行，只有意图识别、情绪分析、槽位抽取退化为规则匹配。在 .env.vm 填好 DASHSCOPE_API_KEY 重启即可自动启用，代码不用改。"
      />

      <a-alert
        v-if="!models.length"
        class="model-alert"
        type="warning"
        show-icon
        message="还没有可用模型"
        description="智能体必须绑定模型，请先在底座「模型配置」里维护模型与音色，再回来创建智能体。"
      />

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'status'">
            <a-tag :color="record.status ? 'green' : 'default'">
              {{ record.status ? '启用' : '停用' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a @click="openDetail(record)">配置</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="status" @click="confirmToggleStatus(record)">
                      {{ record.status ? '停用' : '启用' }}
                    </a-menu-item>
                    <a-menu-item key="remove" @click="confirmRemove(record)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </a-space>
          </template>
          <template v-else-if="column.dataIndex === 'model'">
            {{ record.model || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'voice'">
            {{ record.voice || '—' }}
          </template>
        </template>

        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建智能体</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ item.provider || '—' }}</div>
              </div>
              <a-tag :color="item.status ? 'green' : 'default'">
                {{ item.status ? '启用' : '停用' }}
              </a-tag>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>模型</label>
                <span>{{ item.model || '—' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>音色</label>
                <span>{{ item.voice || '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a @click="openDetail(item)">配置</a>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="status" @click="confirmToggleStatus(item)">
                      {{ item.status ? '停用' : '启用' }}
                    </a-menu-item>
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
      :title="editingId ? '编辑智能体' : '新建智能体'"
      :width="isMobile ? '100%' : 720"
      destroy-on-close
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="智能体名称"
              required
              :validate-status="fieldStatus('name')"
              :help="fieldHelp('name')"
            >
              <a-input v-model:value="form.name" :maxlength="30" placeholder="如 售后回访助手" show-count />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="启用" extra="停用后新呼叫不再装配该智能体">
              <a-switch v-model:checked="form.status" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="模型"
              required
              :validate-status="fieldStatus('modelId')"
              :help="fieldHelp('modelId')"
            >
              <a-select
                v-model:value="form.modelId"
                placeholder="选择底座已配置的模型"
                :options="models.map((item) => ({ label: `${item.name}（${item.model}）`, value: item.id }))"
                @change="handleModelChange"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="厂商">
              <a-input :value="form.provider" disabled placeholder="随模型自动带出" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="音色" extra="只列出该模型下已配置的音色">
              <a-select
                v-model:value="form.voice"
                allow-clear
                placeholder="不选则使用模型默认音色"
                :options="voiceOptions"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="描述">
              <a-input v-model:value="form.description" :maxlength="999" placeholder="这个智能体负责什么" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item label="开场语" extra="留空则由模型先开口；支持 ${变量ID.label} 占位符">
          <a-textarea
            v-model:value="form.greeting"
            :rows="2"
            :maxlength="1999"
            show-count
            placeholder="您好，这里是心飞客服，请问有什么可以帮您？"
          />
        </a-form-item>

        <a-form-item
          label="系统提示词"
          extra="角色、语气、业务边界和禁止事项都在这里约束，最多 20000 字符"
          :validate-status="fieldStatus('instructions')"
          :help="fieldHelp('instructions')"
        >
          <a-textarea
            v-model:value="form.instructions"
            :rows="9"
            :maxlength="20000"
            show-count
            placeholder="你是一名专业的客服坐席……"
          />
        </a-form-item>

        <a-divider orientation="left">语音与断句</a-divider>
        <a-row :gutter="16">
          <a-col :span="8">
            <a-form-item label="VAD 阈值" extra="[-1,1]，越低越灵敏">
              <a-input-number class="xf-w-full"
                v-model:value="form.turnDetectionThreshold"
                :min="-1"
                :max="1"
                :step="0.05"

              />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="断句静音（毫秒）" extra="[200,6000]">
              <a-input-number class="xf-w-full"
                v-model:value="form.silenceDurationMs"
                :min="200"
                :max="6000"
                :step="100"

              />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item
              label="静默引导（毫秒）"
              extra="留空则不提示，[5000,30000]"
              :validate-status="fieldStatus('idleTimeoutMs')"
              :help="fieldHelp('idleTimeoutMs')"
            >
              <a-input-number class="xf-w-full"
                v-model:value="form.idleTimeoutMs"
                :min="5000"
                :max="30000"
                :step="1000"

                placeholder="不启用"
              />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="静默几次后挂机" extra="留空则不挂机，1-10 次">
              <a-input-number class="xf-w-full"
                v-model:value="form.idleHangupCount"
                :min="1"
                :max="10"

                placeholder="不挂机"
              />
            </a-form-item>
          </a-col>
          <a-col :span="16">
            <a-form-item label="静默挂机结束语" extra="留空由模型自动生成">
              <a-input v-model:value="form.idleHangupText" :maxlength="999" placeholder="感谢您的来电，再见。" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item
          label="模型特异参数"
          extra="JSON 对象，留空使用模型默认；额度护栏可填 maxCallSeconds（单通上限秒）/ maxDailySeconds（单日上限秒）/ quotaHangupText（超限结束语），0 表示不限"
          :validate-status="fieldStatus('modelParamsText')"
          :help="fieldHelp('modelParamsText')"
        >
          <a-textarea
            v-model:value="modelParamsText"
            :rows="3"
            placeholder='例如 {"turnDetectionType":"server_vad","maxCallSeconds":300,"maxDailySeconds":1800}'
          />
        </a-form-item>
      </a-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <a-button @click="formVisible = false">取消</a-button>
          <a-button type="primary" :loading="formLoading" @click="submitForm">保存</a-button>
        </div>
      </template>
    </a-drawer>

    <a-drawer v-model:open="detailVisible" title="智能体配置" :width="isMobile ? '100%' : 640">
      <a-spin :spinning="detailLoading">
        <template v-if="detail">
          <a-descriptions bordered :column="1" size="small">
            <a-descriptions-item label="名称">{{ detail.name }}</a-descriptions-item>
            <a-descriptions-item label="厂商 / 模型">{{ detail.provider }} / {{ detail.model || '—' }}</a-descriptions-item>
            <a-descriptions-item label="音色">{{ detail.voice || '模型默认' }}</a-descriptions-item>
            <a-descriptions-item label="状态">
              <a-tag :color="detail.status ? 'green' : 'default'">{{ detail.status ? '启用' : '停用' }}</a-tag>
            </a-descriptions-item>
            <a-descriptions-item label="开场语">{{ detail.greeting || '模型先开口' }}</a-descriptions-item>
            <a-descriptions-item label="系统提示词">
              <pre class="pre">{{ detail.instructions || '—' }}</pre>
            </a-descriptions-item>
            <a-descriptions-item label="断句参数">
              VAD {{ detail.turnDetectionThreshold ?? 0.5 }}，静音 {{ detail.silenceDurationMs ?? 800 }}ms，
              静默引导 {{ detail.idleTimeoutMs ?? '未启用' }}{{ detail.idleTimeoutMs ? 'ms' : '' }}
            </a-descriptions-item>
            <a-descriptions-item label="模型参数">
              <pre class="pre">{{ prettyParams(detail.modelParams) }}</pre>
            </a-descriptions-item>
          </a-descriptions>

          <div class="section-title">技能（{{ detail.skills?.length ?? 0 }}）</div>
          <EmptyState v-if="!detail.skills?.length" compact description="未配置技能" />
          <a-list v-else size="small" bordered :data-source="detail.skills">
            <template #renderItem="{ item }">
              <a-list-item>
                <a-list-item-meta :title="item.skillName" :description="item.description || '—'" />
                <a-tag :color="item.enabled ? 'green' : 'default'">{{ item.enabled ? '启用' : '停用' }}</a-tag>
              </a-list-item>
            </template>
          </a-list>

          <div class="section-title">知识库（{{ detail.knowledges?.length ?? 0 }}）</div>
          <EmptyState v-if="!detail.knowledges?.length" compact description="未配置知识库" />
          <a-list v-else size="small" bordered :data-source="detail.knowledges">
            <template #renderItem="{ item }">
              <a-list-item>
                <a-list-item-meta :title="item.name" :description="`${item.code} · ${item.description || '—'}`" />
                <a-tag :color="item.enabled ? 'green' : 'default'">{{ item.enabled ? '启用' : '停用' }}</a-tag>
              </a-list-item>
            </template>
          </a-list>
        </template>
        <EmptyState v-else-if="!detailLoading" compact description="未取到配置" />
      </a-spin>
    </a-drawer>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);

  &__right {
    margin-left: auto;
  }
}

.model-alert {
  margin-bottom: var(--xf-gap-md);
}

.danger,
.danger-link {
  color: var(--xf-danger);
}

.section-title {
  margin: var(--xf-gap-lg) 0 var(--xf-gap);
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
}

.pre {
  margin: 0;
  font-family: 'SFMono-Regular', Consolas, monospace;
  font-size: var(--xf-font-xs);
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>