<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import dayjs from 'dayjs'
import {
  MODEL_PROTOCOL_LABELS,
  MODEL_PROTOCOL_OPTIONS,
  MODEL_PROVIDER_OPTIONS,
  MODEL_PROVIDER_PRESETS,
  MODEL_TYPE_LABELS,
  createModel,
  getAiStatus,
  getModel,
  listDictOptions,
  pageModels,
  removeModel,
  updateModel,
  verifyModel,
  type CallModel,
  type ModelVerifyResult
} from '@/apis/model'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import { useViewport } from '@/composables/useViewport'
import VoicePanel from './VoicePanel.vue'
import ModelTabPane from './components/ModelTabPane.vue'
import ModelFormDrawer from './components/ModelFormDrawer.vue'
import VerifyDialog from './components/VerifyDialog.vue'

const activeTab = ref('model')
const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出模型列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有模型配置" */
const loadError = ref(false)
const list = ref<CallModel[]>([])
const total = ref(0)
/** 进程内是否装载了大模型客户端，用于区分「库里没模型」和「环境没配 Key」 */
const aiConfigured = ref(true)
const query = reactive({
  name: '',
  provider: undefined as string | undefined,
  protocol: undefined as string | undefined,
  type: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

/** 1200 以下内容区不到 960：收掉「模型地址/创建人/创建时间」，模型地址编辑弹窗里有 */
const { isMobile: isNarrowTable } = useViewport(1200)


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
}))

/**
 * 下拉选项先挂本地常量兜底，再拉后台字典覆盖：
 * 管理员在「系统管理-字典管理」增删厂商/协议，刷新本页即生效，不用改代码。
 */
const providerOptions = ref([...MODEL_PROVIDER_OPTIONS])
const protocolOptions = ref([...MODEL_PROTOCOL_OPTIONS])
const providerMap = ref<Record<string, string>>(
  Object.fromEntries(MODEL_PROVIDER_OPTIONS.map((item) => [item.value, item.label]))
)
const protocolMap = ref<Record<string, string>>({ ...MODEL_PROTOCOL_LABELS })

/** 当前厂商的 OpenAI 兼容预置（未核实的厂商为空，用户自填地址） */
const preset = computed(() => MODEL_PROVIDER_PRESETS[modelForm.provider] ?? null)

/**
 * 协议选择的引导文案：国内大多数厂商只提供 OpenAI 兼容的文本接口，
 * 端对端实时协议需要专用网关适配器，所以一律推荐级联。
 */
const protocolHint = computed(() => {
  const value = modelForm.protocol
  if (value === 'cascaded') {
    return '文本大模型走上方「模型地址」，ASR/TTS 用系统语音配置；DeepSeek、智谱、Kimi、百川、MiniMax 等 OpenAI 兼容大模型都选这个'
  }
  if (value === 'openai-chat') {
    return '纯文本对话端点：只要求 HTTP Chat Completions 接口，ASR/TTS 仍用系统语音配置；填 ws 实时地址请改选专用协议'
  }
  if (value === 'openai-realtime') {
    return '端对端实时协议，需要对应网关的专用适配器；非该网关的厂商请改用「级联」'
  }
  return '决定运行期用哪个适配器连模型'
})

async function loadDictOptions() {
  const [providers, protocols] = await Promise.all([
    listDictOptions('MODEL_PROVIDER'),
    listDictOptions('MODEL_PROTOCOL')
  ])
  if (providers.length) {
    providerOptions.value = providers
    providerMap.value = Object.fromEntries(providers.map((item) => [item.value, item.label]))
  }
  if (protocols.length) {
    protocolOptions.value = protocols
  }
}

function providerLabel(value?: string) {
  if (!value) return '—'
  return providerMap.value[value] ?? value
}

function protocolLabel(value?: string) {
  const key = value || 'openai-realtime'
  return protocolMap.value[key] ?? key
}

function typeLabel(value?: number | string) {
  if (value === undefined || value === '') return '—'
  const key = Number(value)
  return MODEL_TYPE_LABELS[key] ?? `类型 ${value}`
}

function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : value
}

/** 单价是按厂商报价手填的，没填就是没配，列表里明确标「未配置」而不是显示 0 */
function hasPrice(record: CallModel) {
  return (record.promptPricePer1k ?? 0) > 0 || (record.completionPricePer1k ?? 0) > 0
}

/** 后端列是 NOT NULL DEFAULT 0，回填时把 0 还原成「未配置」（空输入框），别让人以为单价就是 0 */
function priceOrNull(value?: number | null) {
  return value && value > 0 ? value : null
}

function priceText(value?: number | null) {
  if (!value || value <= 0) return '—'
  // 千 token 单价通常 4-6 位小数（如 0.0008），不做四舍五入以免显示成 0
  return `¥${Number(value).toFixed(6).replace(/0+$/, '').replace(/\.$/, '')}`
}

const hasFilter = computed(
  () =>
    Boolean(query.name.trim()) ||
    query.provider !== undefined ||
    query.protocol !== undefined ||
    query.type !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '模型列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有模型，换个条件再试'
      : '还没有模型配置，先新建一个'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageModels({ ...query })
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
  query.name = ''
  query.provider = undefined
  query.protocol = undefined
  query.type = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
/** 编辑时后端只回掩码，留空即沿用原 Key */
const apiKeyMask = ref('')
const modelForm = reactive({
  name: '',
  provider: 'dashscope',
  protocol: 'openai-realtime',
  type: 4 as number | undefined,
  model: '',
  url: '',
  apiKey: '',
  /** 额度护栏：null = 继承智能体配置/默认值，0 = 明确不限 */
  maxCallSeconds: null as number | null,
  maxDailySeconds: null as number | null,
  /** 计价：元/千 token，按厂商报价填；null = 未配置，成本记 0 */
  promptPricePer1k: null as number | null,
  completionPricePer1k: null as number | null
})

function resetForm() {
  modelForm.name = ''
  modelForm.provider = 'dashscope'
  modelForm.protocol = 'openai-realtime'
  modelForm.type = 4
  modelForm.model = ''
  modelForm.url = ''
  modelForm.apiKey = ''
  modelForm.maxCallSeconds = null
  modelForm.maxDailySeconds = null
  modelForm.promptPricePer1k = null
  modelForm.completionPricePer1k = null
  apiKeyMask.value = ''
}

function openCreate() {
  editingId.value = null
  resetForm()
  formVisible.value = true
}

async function openEdit(record: CallModel) {
  if (!record.id) return
  resetForm()
  try {
    const res = await getModel(record.id)
    const detail = res.data
    if (!detail) {
      message.error('模型详情读取失败，未打开编辑')
      return
    }
    modelForm.name = detail.name
    modelForm.provider = detail.provider
    modelForm.protocol = detail.protocol || 'openai-realtime'
    modelForm.type = Number(detail.type ?? 4)
    modelForm.model = detail.model
    modelForm.url = detail.url
    modelForm.maxCallSeconds = detail.maxCallSeconds ?? null
    modelForm.maxDailySeconds = detail.maxDailySeconds ?? null
    modelForm.promptPricePer1k = priceOrNull(detail.promptPricePer1k)
    modelForm.completionPricePer1k = priceOrNull(detail.completionPricePer1k)
    // 详情只给掩码，输入框留空，避免明文密钥出现在前端表单里
    apiKeyMask.value = detail.apiKey ?? ''
    /* 详情就绪后才进入编辑态：请求失败或为空时不留 editingId、不开窗 */
    editingId.value = record.id
    formVisible.value = true
  } catch (e) {
    editingId.value = null
    formVisible.value = false
    message.error(getErrorMessage(e))
  }
}

function validateForm() {
  if (!modelForm.name.trim()) return '请填写模型名称'
  if (!modelForm.provider.trim()) return '请选择厂商'
  if (!modelForm.protocol.trim()) return '请选择接入协议'
  if (!modelForm.type) return '请选择模型类型'
  if (!modelForm.model.trim()) return '请填写模型标识'
  if (!modelForm.url.trim()) return '请填写模型地址'
  if (!/^(https?|wss?):\/\//.test(modelForm.url.trim())) return '模型地址必须以 http(s):// 或 ws(s):// 开头'
  if (!editingId.value && !modelForm.apiKey?.trim()) return '请填写模型 Key'
  return ''
}

async function submit() {
  const error = validateForm()
  if (error) {
    message.warning(error)
    return
  }
  formLoading.value = true
  try {
    const payload: CallModel = {
      name: modelForm.name.trim(),
      provider: modelForm.provider.trim(),
      protocol: modelForm.protocol.trim(),
      type: modelForm.type,
      model: modelForm.model.trim(),
      url: modelForm.url.trim(),
      apiKey: modelForm.apiKey?.trim(),
      // 显式传 null：后端按"继承"处理，别把 null 当成 0（0 表示不限）
      maxCallSeconds: modelForm.maxCallSeconds ?? null,
      maxDailySeconds: modelForm.maxDailySeconds ?? null,
      promptPricePer1k: modelForm.promptPricePer1k ?? null,
      completionPricePer1k: modelForm.completionPricePer1k ?? null
    }
    if (editingId.value) {
      payload.id = editingId.value
      // 留空 = 不修改，不能把空串或掩码写进库
      if (!modelForm.apiKey?.trim()) {
        delete payload.apiKey
      }
      await updateModel(payload)
      message.success('模型已更新')
    } else {
      await createModel(payload)
      message.success('模型已创建')
    }
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const verifyingId = ref<Id | null>(null)
const verifyVisible = ref(false)
const verifyResult = ref<ModelVerifyResult | null>(null)
const verifyTarget = ref<CallModel | null>(null)

/** 单段结论 → 页面文案与样式类；ok 为 null 一律按"跳过"呈现，不当失败 */
function stepFlag(ok: boolean | null | undefined) {
  if (ok === true) return { text: '通过', cls: 'verify-step__flag--ok' }
  if (ok === false) return { text: '未通过', cls: 'verify-step__flag--fail' }
  return { text: '跳过', cls: 'verify-step__flag--skip' }
}

function stepTime(millis?: number) {
  return millis && millis > 0 ? `${millis} ms` : '—'
}

/**
 * 接入检测：DNS → TCP → Key 鉴权 → 模型名。
 * 结果用一个独立弹窗展示四段结论，比原来 Modal.info 的拼字符串更好读、也能放下"跳过"这类状态。
 */
async function verify(record: CallModel) {
  if (!record.id || verifyingId.value) return
  verifyingId.value = record.id
  verifyTarget.value = record
  const hide = message.info(`正在检测「${record.name}」…`)
  try {
    const res = await verifyModel(record.id)
    hide.close()
    if (!res.data) {
      message.warning('检测没有返回结果')
      return
    }
    verifyResult.value = res.data
    verifyVisible.value = true
  } catch (e) {
    hide.close()
    message.error(getErrorMessage(e))
  } finally {
    verifyingId.value = null
  }
}

function confirmRemove(record: CallModel) {
  if (!record.id) return
  confirmAction({
    title: '删除模型',
    content: `确认删除「${record.name}」？仍被智能体或音色引用时会被后端拒绝。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeModel(record.id as Id)
        message.success('模型已删除')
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

async function loadAiStatus() {
  try {
    const res = await getAiStatus()
    aiConfigured.value = res.data?.configured !== false
  } catch {
    aiConfigured.value = true
  }
}

onMounted(() => {
  loadDictOptions()
  loadAiStatus()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <el-tabs v-model="activeTab">
        <ModelTabPane
          :query="query"
          :provider-options="providerOptions"
          :protocol-options="protocolOptions"
          :ai-configured="aiConfigured"
          :list="list"
          :loading="loading"
          :pagination="pagination"
          :empty-text="emptyText"
          :load-error="loadError"
          :has-filter="hasFilter"
          :verifying-id="verifyingId"
          :provider-label="providerLabel"
          :protocol-label="protocolLabel"
          :type-label="typeLabel"
          :format-time="formatTime"
          :has-price="hasPrice"
          :price-text="priceText"
          :search="search"
          :reset-query="resetQuery"
          :open-create="openCreate"
          :fetch-list="fetchList"
          :on-table-change="onTableChange"
          :verify="verify"
          :open-edit="openEdit"
          :confirm-remove="confirmRemove"
        />
        <el-tab-pane name="voice" label="音色">
          <VoicePanel />
        </el-tab-pane>
      </el-tabs>
    </div>

    <ModelFormDrawer
      :open="formVisible"
      @update:open="formVisible = $event"
      :editing-id="editingId"
      :is-mobile="isMobile"
      :model-form="modelForm"
      :api-key-mask="apiKeyMask"
      :form-loading="formLoading"
      :provider-options="providerOptions"
      :protocol-options="protocolOptions"
      :submit="submit"
    />

    <VerifyDialog
      :open="verifyVisible"
      @update:open="verifyVisible = $event"
      :result="verifyResult"
      :target="verifyTarget"
    />
  </div>
</template>



