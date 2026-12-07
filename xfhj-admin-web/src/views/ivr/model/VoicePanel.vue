<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { PlusOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import {
  VOICE_CREATE_TYPE_LABELS,
  VOICE_CREATE_TYPE_OPTIONS,
  createModelVoice,
  getModelVoice,
  listModelOptions,
  pageModelVoices,
  removeModelVoice,
  updateModelVoice,
  type CallModelVoice
} from '@/apis/model'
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
const loading = ref(false)
/** 接口失败不当作"还没有音色" */
const loadError = ref(false)
const list = ref<CallModelVoice[]>([])
const total = ref(0)
const modelOptions = ref<{ label: string; value: Id }[]>([])
const query = reactive({
  modelId: undefined as Id | undefined,
  name: '',
  createType: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

const columns = [
  { title: '音色名称', dataIndex: 'name' },
  { title: '所属模型', key: 'modelName' },
  { title: '创建类型', key: 'createType' },
  { title: '音色ID', dataIndex: 'voiceId', ellipsis: true },
  { title: '音色文件', key: 'voiceFile' },
  { title: '描述', dataIndex: 'description', ellipsis: true },
  { title: '创建时间', key: 'createTime' },
  { title: '操作', key: 'action', width: 130, fixed: 'right' as const }
]

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasFilter = computed(
  () => query.modelId !== undefined || Boolean(query.name.trim()) || query.createType !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '音色列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有音色，换个条件再试'
      : '还没有音色，先新建一条'
)

function modelName(value?: Id) {
  if (value === undefined || value === null) return '—'
  const hit = modelOptions.value.find((item) => String(item.value) === String(value))
  return hit?.label ?? `模型 ${value}`
}

function createTypeLabel(value?: number | string) {
  if (value === undefined || value === '') return '—'
  const key = Number(value)
  return VOICE_CREATE_TYPE_LABELS[key] ?? `类型 ${value}`
}

function isUrl(value?: string) {
  return !!value && /^(https?|wss?):\/\//.test(value)
}

function fileKind(value?: string) {
  if (!value) return '—'
  return isUrl(value) ? '外链地址' : '资源文件'
}

function shortId(value?: string) {
  if (!value) return '—'
  return value.length > 18 ? `${value.slice(0, 8)}…${value.slice(-6)}` : value
}

function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : value
}

async function fetchModels() {
  try {
    const res = await listModelOptions()
    modelOptions.value = (res.data ?? []).map((item) => ({ label: item.name, value: item.id }))
  } catch (e) {
    modelOptions.value = []
    message.error(getErrorMessage(e))
  }
}

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageModelVoices({ ...query })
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
  query.modelId = undefined
  query.name = ''
  query.createType = undefined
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
const voiceForm = reactive({
  name: '',
  description: '',
  modelId: undefined as Id | undefined,
  voiceId: '',
  voiceFile: '',
  createType: 0 as number | undefined
})

function resetForm() {
  voiceForm.name = ''
  voiceForm.description = ''
  voiceForm.modelId = undefined
  voiceForm.voiceId = ''
  voiceForm.voiceFile = ''
  voiceForm.createType = 0
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

async function openEdit(record: CallModelVoice) {
  if (!record.id) return
  resetFieldErrors()
  resetForm()
  editingId.value = record.id
  formVisible.value = true
  try {
    const res = await getModelVoice(record.id)
    const detail = res.data
    if (detail) {
      voiceForm.name = detail.name
      voiceForm.description = detail.description ?? ''
      voiceForm.modelId = detail.modelId
      voiceForm.voiceId = detail.voiceId
      voiceForm.voiceFile = detail.voiceFile
      voiceForm.createType = Number(detail.createType ?? 0)
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function validateForm() {
  if (!voiceForm.modelId) return failField('modelId', '请选择所属模型')
  if (!voiceForm.name.trim()) return failField('name', '请填写音色名称')
  if (!voiceForm.voiceId.trim()) return failField('voiceId', '请填写音色ID，这是传给模型的实际音色值')
  const voiceFile = voiceForm.voiceFile.trim()
  if (voiceFile && !isUrl(voiceFile) && /\s/.test(voiceFile)) return failField('voiceFile', '音色文件ID不能包含空格')
  return true
}

async function submit() {
  if (!validateForm()) return
  resetFieldErrors()
  formLoading.value = true
  try {
    const payload: CallModelVoice = {
      name: voiceForm.name.trim(),
      description: voiceForm.description.trim(),
      modelId: voiceForm.modelId as Id,
      voiceId: voiceForm.voiceId.trim(),
      voiceFile: voiceForm.voiceFile.trim(),
      createType: voiceForm.createType
    }
    if (editingId.value) {
      payload.id = editingId.value
      await updateModelVoice(payload)
      message.success('音色已更新')
    } else {
      await createModelVoice(payload)
      message.success('音色已创建')
    }
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: CallModelVoice) {
  if (!record.id) return
  confirmAction({
    title: '删除音色',
    content: `确认删除「${record.name}」？被智能体选用时会拒绝删除。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeModelVoice(record.id as Id)
        message.success('音色已删除')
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

onMounted(() => {
  fetchModels()
  fetchList()
})
</script>

<template>
  <div class="voice-panel">
    <div class="toolbar">
      <a-select class="xf-w-200"
        v-model:value="query.modelId"
        allow-clear
        placeholder="所属模型"

        :options="modelOptions"
      />
      <a-input class="xf-w-200" v-model:value="query.name" allow-clear placeholder="音色名称，支持模糊" />
      <a-select class="xf-w-150"
        v-model:value="query.createType"
        allow-clear
        placeholder="创建类型"

        :options="VOICE_CREATE_TYPE_OPTIONS"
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
          新建音色
        </a-button>
      </div>
    </div>

    <a-alert
      type="info"
      show-icon
      message="音色ID 是真正传给模型的取值（如 Raymond、qwen-audio-…-scvoice-…）；音色文件放资源文件ID或可访问的音频地址，用于试听与克隆留档。同一模型下音色ID 不可重复。"
      class="xf-mb-md"
    />

    <a-table
      v-if="!isMobile"
      :columns="columns"
      :data-source="list"
      :loading="loading"
      :pagination="pagination"
      :scroll="{ x: 1000 }"
      row-key="id"
      size="small"
      @change="onTableChange"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'modelName'">
          {{ modelName(record.modelId) }}
        </template>
        <template v-else-if="column.key === 'createType'">
          <a-tag>{{ createTypeLabel(record.createType) }}</a-tag>
        </template>
        <template v-else-if="column.key === 'voiceFile'">
          <template v-if="isUrl(record.voiceFile)">
            <a :href="record.voiceFile" target="_blank" rel="noreferrer">试听</a>
          </template>
          <template v-else-if="record.voiceFile">
            <span :title="record.voiceFile">{{ shortId(record.voiceFile) }}</span>
          </template>
          <template v-else>—</template>
        </template>
        <template v-else-if="column.key === 'createTime'">
          {{ formatTime(record.createTime) }}
        </template>
        <template v-else-if="column.key === 'action'">
          <a-space>
            <a @click="openEdit(record)">编辑</a>
            <a class="danger-link" @click="confirmRemove(record)">删除</a>
          </a-space>
        </template>
      </template>
      <template #emptyText>
        <EmptyState :description="emptyText">
          <template #action>
            <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
            <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
            <a-button v-else type="primary" @click="openCreate">新建音色</a-button>
          </template>
        </EmptyState>
      </template>
    </a-table>

    <template v-else>
      <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
        <template #empty-action>
          <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
          <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
          <a-button v-else type="primary" @click="openCreate">新建音色</a-button>
        </template>
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div class="xf-mcard__title">{{ item.name }}</div>
            <div class="xf-mcard__sub">{{ modelName(item.modelId) }} · {{ createTypeLabel(item.createType) }}</div>
          </div>
          <div class="xf-mcard__rows">
            <div class="xf-mcard__row"><span>音色ID</span><b>{{ item.voiceId }}</b></div>
            <div class="xf-mcard__row"><span>音色文件</span><b>{{ shortId(item.voiceFile) }}</b></div>
            <div class="xf-mcard__row"><span>描述</span><b>{{ item.description || '—' }}</b></div>
          </div>
          <div class="xf-mcard__actions">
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

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑音色' : '新建音色'"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="音色名称" required :validate-status="fieldStatus('name')" :help="fieldHelp('name')">
              <a-input v-model:value="voiceForm.name" placeholder="如 林川野-客服女声" :maxlength="60" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="所属模型" required :validate-status="fieldStatus('modelId')" :help="fieldHelp('modelId')">
              <a-select v-model:value="voiceForm.modelId" :options="modelOptions" placeholder="选择所属模型" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="创建类型" required>
              <a-select v-model:value="voiceForm.createType" :options="VOICE_CREATE_TYPE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="音色ID" required :validate-status="fieldStatus('voiceId')" :help="fieldHelp('voiceId')">
              <a-input v-model:value="voiceForm.voiceId" placeholder="传给模型的值，如 Raymond" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="音色文件" extra="选填：放资源文件ID 或音频地址用于试听留档；火山这类只认音色ID 的厂商可以不填" :validate-status="fieldStatus('voiceFile')" :help="fieldHelp('voiceFile')">
              <a-input
                v-model:value="voiceForm.voiceFile"
                placeholder="选填，资源文件ID 或 http(s) 音频地址"
              />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="描述">
              <a-textarea v-model:value="voiceForm.description" :rows="3" placeholder="音色特点、适用场景" :maxlength="200" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.danger-link {
  color: var(--xf-danger);
}
</style>
