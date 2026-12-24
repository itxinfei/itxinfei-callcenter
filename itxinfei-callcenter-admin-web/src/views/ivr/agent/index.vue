<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, Refresh } from '@element-plus/icons-vue'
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
import { xfTagType } from '@/consts/status'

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

function handleTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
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
    message.success(editingId.value ? '智能体已保存，下次呼叫生效' : '智能体已创建')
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
        message.success('智能体已删除')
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
    message.success(status ? '智能体已启用' : '智能体已停用')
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
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">智能体</span>
            <el-input class="xf-w-180" v-model="query.name" clearable placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">厂商</span>
            <el-select class="xf-w-150"
 v-model="query.provider"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in providerOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-120"
 v-model="query.status"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建智能体' }}
          </el-button>
        </div>
      </div>

      <el-alert
 v-if="!aiConfigured"
 class="model-alert"
 type="info"
 show-icon
 title="当前部署未接入大模型，AI 节点走规则兜底"
 description="话务、坐席、工单、话单、报表全部照常运行，只有意图识别、情绪分析、槽位抽取退化为规则匹配。在 .env.vm 填好 DASHSCOPE_API_KEY 重启即可自动启用，代码不用改。"
      />

      <el-alert
 v-if="!models.length"
 class="model-alert"
 type="warning"
 show-icon
 title="还没有可用模型"
 description="智能体必须绑定模型，请先在底座「模型配置」里维护模型与音色，再回来创建智能体。"
      />

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="智能体名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="provider" label="厂商" width="90">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.status ? 'green' : 'default')">
        {{ row.status ? '启用' : '停用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="createTime" label="创建时间" width="120">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="190">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a @click="openDetail(row)">配置</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="status" @click="confirmToggleStatus(row)">
        {{ row.status ? '停用' : '启用' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="智能体名称" width="140" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="provider" label="厂商" width="100">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="model" label="模型" width="210" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.model || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="voice" label="音色" width="100">
        <template #default="{ row }">
        {{ row.voice || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.status ? 'green' : 'default')">
        {{ row.status ? '启用' : '停用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="createTime" label="创建时间" width="150">
        </el-table-column>
        <el-table-column v-else label="操作" width="200">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a @click="openDetail(row)">配置</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="status" @click="confirmToggleStatus(row)">
        {{ row.status ? '停用' : '启用' }}
        </el-dropdown-item>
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
        <el-button v-else type="primary" @click="openCreate">新建智能体</el-button>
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
        @change="handleTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ item.provider || '—' }}</div>
              </div>
              <el-tag :type="xfTagType(item.status ? 'green' : 'default')">
                {{ item.status ? '启用' : '停用' }}
              </el-tag>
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
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="status" @click="confirmToggleStatus(item)">
                      {{ item.status ? '停用' : '启用' }}
                    </el-dropdown-item>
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
      :title="editingId ? '编辑智能体' : '新建智能体'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="智能体名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" :maxlength="30" placeholder="如 售后回访助手" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用" >
              <el-switch v-model="form.status" />
            <div class="form-hint">停用后新呼叫不再装配该智能体</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="模型"
 required
              
              :error="fieldHelp('modelId')"
            >
              <el-select
 v-model="form.modelId"
 placeholder="选择底座已配置的模型"
                
                @change="handleModelChange"
              >
<el-option v-for="(opt, optIdx) in models.map((item) => ({ label: `${item.name}（${item.model}）`, value: item.id }))" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="厂商">
              <el-input :value="form.provider" disabled placeholder="随模型自动带出" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="音色" >
              <el-select
 v-model="form.voice"
 clearable
 placeholder="不选则使用模型默认音色"
                
              >
<el-option v-for="(opt, optIdx) in voiceOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">只列出该模型下已配置的音色</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="描述">
              <el-input v-model="form.description" :maxlength="999" placeholder="这个智能体负责什么" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="开场语" >
          <el-input type="textarea"
 v-model="form.greeting"
            :rows="2"
            :maxlength="1999"
 show-word-limit
 placeholder="您好，这里是心飞客服，请问有什么可以帮您？"
          />
        <div class="form-hint">留空则由模型先开口；支持 ${变量ID.label} 占位符</div>
</el-form-item>

        <el-form-item
 label="系统提示词"
 
          
          :error="fieldHelp('instructions')"
        >
          <el-input type="textarea"
 v-model="form.instructions"
            :rows="9"
            :maxlength="20000"
 show-word-limit
 placeholder="你是一名专业的客服坐席……"
          />
        <div class="form-hint">角色、语气、业务边界和禁止事项都在这里约束，最多 20000 字符</div>
</el-form-item>

        <el-divider content-position="left">语音与断句</el-divider>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="VAD 阈值" >
              <el-input-number class="xf-w-full"
 v-model="form.turnDetectionThreshold"
                :min="-1"
                :max="1"
                :step="0.05"

              />
            <div class="form-hint">[-1,1]，越低越灵敏</div>
</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="断句静音（毫秒）" >
              <el-input-number class="xf-w-full"
 v-model="form.silenceDurationMs"
                :min="200"
                :max="6000"
                :step="100"

              />
            <div class="form-hint">[200,6000]</div>
</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="静默引导（毫秒）"
 
              
              :error="fieldHelp('idleTimeoutMs')"
            >
              <el-input-number class="xf-w-full"
 v-model="form.idleTimeoutMs"
                :min="5000"
                :max="30000"
                :step="1000"

 placeholder="不启用"
              />
            <div class="form-hint">留空则不提示，[5000,30000]</div>
</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="静默几次后挂机" >
              <el-input-number class="xf-w-full"
 v-model="form.idleHangupCount"
                :min="1"
                :max="10"

 placeholder="不挂机"
              />
            <div class="form-hint">留空则不挂机，1-10 次</div>
</el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="静默挂机结束语" >
              <el-input v-model="form.idleHangupText" :maxlength="999" placeholder="感谢您的来电，再见。" />
            <div class="form-hint">留空由模型自动生成</div>
</el-form-item>
          </el-col>
        </el-row>

        <el-form-item
 label="模型特异参数"
 
          
          :error="fieldHelp('modelParamsText')"
        >
          <el-input type="textarea"
 v-model="modelParamsText"
            :rows="3"
 placeholder='例如 {"turnDetectionType":"server_vad","maxCallSeconds":300,"maxDailySeconds":1800}'
          />
        <div class="form-hint">JSON 对象，留空使用模型默认；额度护栏可填 maxCallSeconds（单通上限秒）/ maxDailySeconds（单日上限秒）/ quotaHangupText（超限结束语），0 表示不限</div>
</el-form-item>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
        </div>
      </template>
    </el-drawer>

    <el-drawer v-model="detailVisible" title="智能体配置" :size="isMobile ? '100%' : 640">
      <div class="xf-spin-box"  v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions border :column="1" size="small">
            <el-descriptions-item label="名称">{{ detail.name }}</el-descriptions-item>
            <el-descriptions-item label="厂商 / 模型">{{ detail.provider }} / {{ detail.model || '—' }}</el-descriptions-item>
            <el-descriptions-item label="音色">{{ detail.voice || '模型默认' }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="xfTagType(detail.status ? 'green' : 'default')">{{ detail.status ? '启用' : '停用' }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="开场语">{{ detail.greeting || '模型先开口' }}</el-descriptions-item>
            <el-descriptions-item label="系统提示词">
              <pre class="pre">{{ detail.instructions || '—' }}</pre>
            </el-descriptions-item>
            <el-descriptions-item label="断句参数">
 VAD {{ detail.turnDetectionThreshold ?? 0.5 }}，静音 {{ detail.silenceDurationMs ?? 800 }}ms，
              静默引导 {{ detail.idleTimeoutMs ?? '未启用' }}{{ detail.idleTimeoutMs ? 'ms' : '' }}
            </el-descriptions-item>
            <el-descriptions-item label="模型参数">
              <pre class="pre">{{ prettyParams(detail.modelParams) }}</pre>
            </el-descriptions-item>
          </el-descriptions>

          <div class="section-title">技能（{{ detail.skills?.length ?? 0 }}）</div>
          <EmptyState v-if="!detail.skills?.length" compact description="未配置技能" />
          <ul v-else class="xf-plain-list">
            <li v-for="(item, idx) in detail.skills" :key="idx" class="xf-plain-list__item">
              <div class="xf-plain-list__main">
                <div class="xf-plain-list__title">{{ item.skillName }}</div>
                <div class="xf-plain-list__desc">{{ item.description || '—' }}</div>
              </div>
              <el-tag :type="xfTagType(item.enabled ? 'green' : 'default')">{{ item.enabled ? '启用' : '停用' }}</el-tag>
            </li>
          </ul>

          <div class="section-title">知识库（{{ detail.knowledges?.length ?? 0 }}）</div>
          <EmptyState v-if="!detail.knowledges?.length" compact description="未配置知识库" />
          <ul v-else class="xf-plain-list">
            <li v-for="(item, idx) in detail.knowledges" :key="idx" class="xf-plain-list__item">
              <div class="xf-plain-list__main">
                <div class="xf-plain-list__title">{{ item.name }}</div>
                <div class="xf-plain-list__desc">{{ item.code }} · {{ item.description || '—' }}</div>
              </div>
              <el-tag :type="xfTagType(item.enabled ? 'green' : 'default')">{{ item.enabled ? '启用' : '停用' }}</el-tag>
            </li>
          </ul>
        </template>
        <EmptyState v-else-if="!detailLoading" compact description="未取到配置" />
      </div>
    </el-drawer>
  </div>
</template>

<style scoped lang="less">
.model-alert {
  margin-bottom: var(--xf-gap-md);
}

.danger,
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