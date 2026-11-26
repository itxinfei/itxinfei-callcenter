<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import { PlusOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import {
  MODEL_PROTOCOL_LABELS,
  MODEL_PROTOCOL_OPTIONS,
  MODEL_PROVIDER_OPTIONS,
  MODEL_TYPE_LABELS,
  MODEL_TYPE_OPTIONS,
  createModel,
  getAiStatus,
  getModel,
  listDictOptions,
  pageModels,
  probeModel,
  removeModel,
  updateModel,
  type CallModel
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
const loading = ref(false)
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

const columns = [
  { title: '模型名称', dataIndex: 'name', width: 110 },
  { title: '厂商', key: 'provider', width: 130 },
  { title: '接入协议', key: 'protocol', width: 110 },
  { title: '类型', key: 'type', width: 90 },
  { title: '模型标识', dataIndex: 'model', width: 170, ellipsis: true },
  { title: '模型地址', dataIndex: 'url', ellipsis: true },
  { title: '创建人', dataIndex: 'createUserName', width: 90 },
  { title: '创建时间', key: 'createTime', width: 140 },
  { title: '操作', key: 'action', width: 160, fixed: 'right' as const }
]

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

async function fetchList() {
  loading.value = true
  try {
    const res = await pageModels({ ...query })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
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
  apiKey: ''
})

function resetForm() {
  modelForm.name = ''
  modelForm.provider = 'dashscope'
  modelForm.protocol = 'openai-realtime'
  modelForm.type = 4
  modelForm.model = ''
  modelForm.url = ''
  modelForm.apiKey = ''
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
      apiKey: modelForm.apiKey?.trim()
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

const probingId = ref<Id | null>(null)

async function probe(record: CallModel) {
  if (!record.id || probingId.value) return
  probingId.value = record.id
  const hide = message.loading(`正在探测「${record.name}」…`, 0)
  try {
    const res = await probeModel(record.id)
    const data = res.data
    hide()
    if (!data) {
      message.warning('探测没有返回结果')
      return
    }
    Modal.info({
      title: `连通性探测 · ${record.name}`,
      width: 520,
      content: h('div', { style: 'line-height:1.9;font-size:13px' }, [
        h('div', [
          h('b', '结果：'),
          h(
            'span',
            { style: data.reachable ? 'color:#16a34a' : 'color:#dc2626' },
            data.reachable ? 'TCP 可达' : '不可达'
          )
        ]),
        h('div', [h('b', '地址：'), h('span', `${data.host || '—'}:${data.port ?? '—'}`)]),
        h('div', [
          h('b', '耗时：'),
          h('span', `域名 ${data.dnsMillis >= 0 ? data.dnsMillis + ' ms' : '失败'} · 建连 ${data.connectMillis >= 0 ? data.connectMillis + ' ms' : '未建立'}`)
        ]),
        h('div', [h('b', '说明：'), h('span', data.message)]),
        h('div', { style: 'color:#8c8c8c;margin-top:6px' }, `探测时间 ${data.checkedAt}；仅验证网络层，不代表 Key 和模型名都正确。`)
      ])
    })
  } catch (e) {
    hide()
    message.error(getErrorMessage(e))
  } finally {
    probingId.value = null
  }
}

function confirmRemove(record: CallModel) {
  if (!record.id) return
  Modal.confirm({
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
        <a-input v-model:value="query.name" allow-clear placeholder="模型名称，支持模糊" style="width: 200px" />
        <a-select
          v-model:value="query.provider"
          allow-clear
          placeholder="厂商"
          style="width: 170px"
          :options="providerOptions"
        />
        <a-select
          v-model:value="query.protocol"
          allow-clear
          placeholder="接入协议"
          style="width: 190px"
          :options="protocolOptions"
        />
        <a-select
          v-model:value="query.type"
          allow-clear
          placeholder="模型类型"
          style="width: 150px"
          :options="MODEL_TYPE_OPTIONS"
        />
        <a-button type="primary" @click="search">
          <SearchOutlined />
          查询
        </a-button>
        <a-button @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            新建模型
          </a-button>
        </div>
      </div>

      <a-alert
        type="info"
        show-icon
        message="模型配置决定智能体实时通话用哪个语音大模型。列表不展示 API Key，编辑时才从详情接口读取；智能体页面装配模型时从这里取选项。"
        style="margin-bottom: 16px"
      />

      <a-alert
        v-if="!aiConfigured"
        type="warning"
        show-icon
        message="当前进程未装载大模型客户端"
        description="这里的模型用于实时语音通话；而意图识别、情绪分析、槽位抽取走的是 .env.vm 里的 DASHSCOPE_API_KEY。填好 Key 重启后端即自动启用，不填也能正常通话，AI 节点按规则兜底。"
        style="margin-bottom: 16px"
      />

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="middle"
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
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="probe(record)">{{ probingId === record.id ? '探测中' : '探测' }}</a>
              <a @click="openEdit(record)">编辑</a>
              <a class="danger-link" @click="confirmRemove(record)">删除</a>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="还没有模型配置，先新建一个" />
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" empty-description="还没有模型配置">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.name }}</div>
              <div class="xf-mcard__sub">{{ providerLabel(item.provider) }} · {{ protocolLabel(item.protocol) }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>模型标识</span><b>{{ item.model }}</b></div>
              <div class="xf-mcard__row"><span>模型地址</span><b class="url-text">{{ item.url }}</b></div>
              <div class="xf-mcard__row"><span>创建时间</span><b>{{ formatTime(item.createTime) }}</b></div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" :loading="probingId === item.id" @click="probe(item)">探测</a-button>
              <a-button size="small" @click="openEdit(item)">编辑</a-button>
              <a-button size="small" danger @click="confirmRemove(item)">删除</a-button>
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

    <a-modal
      v-model:open="formVisible"
      class="xf-model-modal"
      :title="editingId ? '编辑模型' : '新建模型'"
      :confirm-loading="formLoading"
      width="600px"
      ok-text="保存"
      @ok="submit"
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
            <a-form-item label="接入协议" required>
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
              <a-input v-model:value="modelForm.model" placeholder="如 qwen3.8-omni-flash-realtime" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="模型地址" required>
              <a-input v-model:value="modelForm.url" placeholder="实时接口地址，http(s) 或 ws(s) 开头" />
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
        </a-row>
      </a-form>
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
</style>

<style lang="less">
/* a-row 的 gutter 通过内联负边距实现，弹窗内容区默认 overflow:auto 时会露出 8px 滚动条；
   这里只在本页弹窗内裁掉这 8px 补偿，不影响列间距与内容 */
.xf-model-modal .ant-modal-body {
  overflow-x: clip;
}
</style>


