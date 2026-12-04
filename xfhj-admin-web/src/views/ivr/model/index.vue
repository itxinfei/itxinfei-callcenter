<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { PlusOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import {
  MODEL_PROTOCOL_LABELS,
  MODEL_PROTOCOL_OPTIONS,
  MODEL_PROVIDER_OPTIONS,
  MODEL_PROVIDER_PRESETS,
  MODEL_TYPE_LABELS,
  MODEL_TYPE_OPTIONS,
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
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import VoicePanel from './VoicePanel.vue'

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

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '模型名称', dataIndex: 'name', width: 130, ellipsis: true },
        { title: '厂商', key: 'provider', width: 100 },
        { title: '接入协议', key: 'protocol', width: 100 },
        { title: '类型', key: 'type', width: 80 },
        { title: '单价', key: 'price', width: 100 },
        { title: '操作', key: 'action', width: 140 }
      ]
    : [
        { title: '模型名称', dataIndex: 'name' },
        { title: '厂商', key: 'provider' },
        { title: '接入协议', key: 'protocol' },
        { title: '类型', key: 'type' },
        { title: '模型标识', dataIndex: 'model', ellipsis: true },
        { title: '模型地址', dataIndex: 'url', ellipsis: true },
        { title: '单价（元/千 token）', key: 'price', width: 170 },
        { title: '创建人', dataIndex: 'createUserName' },
        { title: '创建时间', key: 'createTime', width: 150 },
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
  editingId.value = record.id
  formVisible.value = true
  try {
    const res = await getModel(record.id)
    const detail = res.data
    if (detail) {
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
    }
  } catch (e) {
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
  const hide = message.loading(`正在检测「${record.name}」…`, 0)
  try {
    const res = await verifyModel(record.id)
    hide()
    if (!res.data) {
      message.warning('检测没有返回结果')
      return
    }
    verifyResult.value = res.data
    verifyVisible.value = true
  } catch (e) {
    hide()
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
      <a-tabs v-model:activeKey="activeTab">
        <a-tab-pane key="model" tab="模型">
      <div class="toolbar">
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">模型</span>
            <a-input class="xf-w-170" v-model:value="query.name" allow-clear placeholder="名称，支持模糊" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">厂商</span>
            <a-select class="xf-w-130"
              v-model:value="query.provider"
              allow-clear
              placeholder="全部"
              :options="providerOptions"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">接入协议</span>
            <a-select class="xf-w-150"
              v-model:value="query.protocol"
              allow-clear
              placeholder="全部"
              :options="protocolOptions"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">模型类型</span>
            <a-select class="xf-w-120"
              v-model:value="query.type"
              allow-clear
              placeholder="全部"
              :options="MODEL_TYPE_OPTIONS"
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
            {{ isMobile ? '新建' : '新建模型' }}
          </a-button>
        </div>
      </div>

      <a-alert
        type="info"
        show-icon
        message="模型配置决定智能体实时通话用哪个语音大模型。列表不展示 API Key，编辑时才从详情接口读取；智能体页面装配模型时从这里取选项。"
        class="xf-mb-md"
      />

      <a-alert
        v-if="!aiConfigured"
        type="warning"
        show-icon
        message="当前进程未装载大模型客户端"
        description="这里的模型用于实时语音通话；而意图识别、情绪分析、槽位抽取走的是 .env.vm 里的 DASHSCOPE_API_KEY。填好 Key 重启后端即自动启用，不填也能正常通话，AI 节点按规则兜底。"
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
          <template v-if="column.key === 'provider'">
            {{ providerLabel(record.provider) }}
          </template>
          <template v-else-if="column.key === 'protocol'">
            <a-tag color="blue">{{ protocolLabel(record.protocol) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'type'">
            <a-tag>{{ typeLabel(record.type) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'createTime'">
            {{ formatTime(record.createTime) }}
          </template>
          <template v-else-if="column.key === 'price'">
            <template v-if="hasPrice(record)">
              <span class="price-text">入 {{ priceText(record.promptPricePer1k) }} / 出 {{ priceText(record.completionPricePer1k) }}</span>
            </template>
            <span v-else class="price-empty">未配置</span>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="verify(record)">{{ verifyingId === record.id ? '检测中' : '检测' }}</a>
              <a @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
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
              <a-button v-else type="primary" @click="openCreate">新建模型</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.name }}</div>
              <div class="xf-mcard__sub">{{ providerLabel(item.provider) }} · {{ protocolLabel(item.protocol) }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>标识</span><b>{{ item.model }}</b></div>
              <div class="xf-mcard__row"><span>地址</span><b class="url-text">{{ item.url }}</b></div>
              <div class="xf-mcard__row">
                <span>单价</span>
                <b>{{ hasPrice(item) ? `入 ${priceText(item.promptPricePer1k)} / 出 ${priceText(item.completionPricePer1k)}` : '未配置' }}</b>
              </div>
              <div class="xf-mcard__row"><span>创建</span><b>{{ formatTime(item.createTime) }}</b></div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" :loading="verifyingId === item.id" @click="verify(item)">检测</a-button>
              <a-button size="small" @click="openEdit(item)">编辑</a-button>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a-button size="small">更多</a-button>
                <template #overlay>
                  <a-menu>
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
        </a-tab-pane>
        <a-tab-pane key="voice" tab="音色">
          <VoicePanel />
        </a-tab-pane>
      </a-tabs>
    </div>

    <a-drawer
      v-model:open="formVisible"
      :title="editingId ? '编辑模型' : '新建模型'"
      :width="isMobile ? '100%' : 720"
      destroy-on-close
    >
      <a-form layout="vertical">
        <a-row :gutter="16" class="xf-model-form-row">
          <a-col :span="12">
            <a-form-item label="模型名称" required>
              <a-input v-model:value="modelForm.name" placeholder="如 实时多模态-主力" :maxlength="60" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="厂商" required>
              <a-select
                v-model:value="modelForm.provider"
                :options="providerOptions"
                show-search
                placeholder="选择或输入厂商标识"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="接入协议" required :extra="protocolHint">
              <a-select
                v-model:value="modelForm.protocol"
                :options="protocolOptions"
                show-search
                placeholder="选择协议族，决定走哪个适配器"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="模型类型" required>
              <a-select v-model:value="modelForm.type" :options="MODEL_TYPE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="模型标识" required>
              <a-input v-model:value="modelForm.model" placeholder="如 qwen3.8-flash 或 deepseek-flash" />
              <div v-if="preset" class="preset-row">
                <span class="preset-label">代表型号</span>
                <a-tag
                  v-for="item in preset.models"
                  :key="item"
                  class="preset-tag"
                  @click="modelForm.model = item"
                >{{ item }}</a-tag>
              </div>
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="模型地址" required extra="OpenAI 兼容地址填到版本号即可，系统自动补对话接口路径">
              <a-input v-model:value="modelForm.url" placeholder="填厂商控制台的 OpenAI 兼容地址" />
              <div v-if="preset" class="preset-row">
                <span class="preset-label">常用地址</span>
                <a class="preset-link" @click="modelForm.url = preset.url">{{ preset.url }}</a>
              </div>
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="模型 Key" :required="!editingId">
              <a-input-password
                v-model:value="modelForm.apiKey"
                autocomplete="new-password"
                :placeholder="editingId ? `已加密保存 ${apiKeyMask}，留空表示不修改` : '将加密后保存，页面不再回显明文'"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="单通时长上限（秒）"
              extra="留空继承智能体配置或默认 300；0 表示不限。到点让模型念完结束语再挂"
            >
              <a-input-number
                v-model:value="modelForm.maxCallSeconds"
                class="xf-w-full"
                :min="0"
                :precision="0"
                placeholder="默认 300"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="单日额度上限（秒）"
              extra="留空继承或默认 1800；到点直接拒接新通话，不建连接、零计费"
            >
              <a-input-number
                v-model:value="modelForm.maxDailySeconds"
                class="xf-w-full"
                :min="0"
                :precision="0"
                placeholder="默认 1800"
              />
            </a-form-item>
          </a-col>
        </a-row>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="输入单价（元/千 token）"
              extra="按厂商报价填；留空或 0 表示未配置，通话成本记 0，不猜价格"
            >
              <a-input-number
                v-model:value="modelForm.promptPricePer1k"
                class="xf-w-full"
                :min="0"
                :precision="6"
                placeholder="如 0.0008"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="输出单价（元/千 token）"
              extra="同上，输出通常比输入贵；两项都没配时详情页显示「模型未配置单价」"
            >
              <a-input-number
                v-model:value="modelForm.completionPricePer1k"
                class="xf-w-full"
                :min="0"
                :precision="6"
                placeholder="如 0.002"
              />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <a-button @click="formVisible = false">取消</a-button>
          <a-button type="primary" :loading="formLoading" @click="submit">保存</a-button>
        </div>
      </template>
    </a-drawer>

    <a-modal
      v-model:open="verifyVisible"
      :title="`检测结果 · ${verifyTarget?.name ?? ''}`"
      width="640px"
      :footer="null"
    >
      <div v-if="verifyResult" class="verify-body">
        <div
          class="verify-summary"
          :class="verifyResult.healthy ? 'verify-summary--ok' : 'verify-summary--warn'"
        >
          {{ verifyResult.conclusion || '检测完成' }}
        </div>
        <div class="verify-meta">
          {{ verifyResult.protocol || '—' }} · {{ verifyResult.model || '—' }} ·
          {{ verifyResult.host || '—' }}:{{ verifyResult.port ?? '—' }}
        </div>
        <div v-for="item in verifyResult.steps" :key="item.code" class="verify-step">
          <span class="verify-step__flag" :class="stepFlag(item.ok).cls">{{ stepFlag(item.ok).text }}</span>
          <div class="verify-step__body">
            <div class="verify-step__title">
              <span>{{ item.title }}</span>
              <span class="verify-step__time">{{ stepTime(item.millis) }}</span>
            </div>
            <div class="verify-step__detail">{{ item.detail }}</div>
          </div>
        </div>
        <div v-if="verifyResult.advice" class="verify-advice">建议：{{ verifyResult.advice }}</div>
        <div class="verify-foot">检测时间 {{ verifyResult.checkedAt }}</div>
      </div>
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

.url-text {
  word-break: break-all;
  text-align: right;
}

/* 厂商预置：地址与代表型号点一下就填，不自动覆盖已填内容 */
.preset-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--xf-gap-2xs);
  margin-top: var(--xf-gap-2xs);
}

.preset-label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.preset-tag {
  cursor: pointer;
  margin: 0;
}

.preset-link {
  color: var(--xf-primary);
  word-break: break-all;
}

/* 检测结果：四段结论逐行展示，"跳过"用中性色，避免和"未通过"混淆 */
.verify-summary {
  font-weight: 600;
  margin-bottom: var(--space-2);
}

.verify-summary--ok {
  color: var(--xf-success, #16a34a);
}

.verify-summary--warn {
  color: var(--xf-danger, #dc2626);
}

.verify-meta {
  color: var(--xf-text-muted, #8c8c8c);
  margin-bottom: var(--space-3);
  word-break: break-all;
}

.price-text {
  color: var(--xf-text-2, #595959);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.price-empty {
  color: var(--xf-text-muted, #8c8c8c);
}

.verify-step {
  display: flex;
  gap: var(--space-3);
  padding-block: var(--space-2);
  border-bottom: 1px solid var(--xf-border, #f0f0f0);
}

.verify-step__flag {
  flex: 0 0 auto;
  min-width: var(--space-14, 56px);
  font-weight: 600;
}

.verify-step__flag--ok {
  color: var(--xf-success, #16a34a);
}

.verify-step__flag--fail {
  color: var(--xf-danger, #dc2626);
}

.verify-step__flag--skip {
  color: var(--xf-text-muted, #8c8c8c);
}

.verify-step__body {
  flex: 1;
  min-width: var(--space-0, 0);
}

.verify-step__title {
  display: flex;
  justify-content: space-between;
  gap: var(--space-2);
}

.verify-step__time {
  color: var(--xf-text-muted, #8c8c8c);
  font-size: var(--xf-font-xs);
}

.verify-step__detail {
  color: var(--xf-text-muted, #8c8c8c);
  word-break: break-all;
}

.verify-advice {
  margin-top: var(--space-3);
}

.verify-foot {
  margin-top: var(--space-2);
  color: var(--xf-text-muted, #8c8c8c);
  font-size: var(--xf-font-xs);
}
</style>



