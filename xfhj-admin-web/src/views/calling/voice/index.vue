<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { FilterOutlined, PlusOutlined, QuestionCircleOutlined, ReloadOutlined, SoundOutlined, UploadOutlined } from '@ant-design/icons-vue'
import {
  VOICE_FORMAT_OPTIONS,
  VOICE_PURPOSE_OPTIONS,
  changeVoiceFileEnabled,
  createVoiceFile,
  getVoiceFileUrl,
  pageVoiceFiles,
  pregenerateVoice,
  pregenerateVoiceBatch,
  fetchTtsPregenTask,
  removeVoiceFile,
  retryTtsPregenFailed,
  updateVoiceFile,
  uploadVoiceAudio,
  type TtsPregenTask,
  type VoiceFile
} from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const loading = ref(false)
/** 接口失败不当作"还没有语音文件" */
const loadError = ref(false)
const list = ref<VoiceFile[]>([])
const total = ref(0)
const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「格式/文件ID」，名称列加省略号，避免长文件名把表格撑出横向滚动 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出语音列表 */
const filtersOpen = ref(false)
const query = reactive({
  name: '',
  purpose: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '文件名称', dataIndex: 'name', width: 150, ellipsis: true },
        { title: '用途', key: 'purpose', width: 90 },
        { title: '时长', key: 'duration', width: 70, align: 'right' },
        { title: '启用', key: 'enabled', width: 70 },
        { title: '操作', key: 'action', width: 140 }
      ]
    : [
        { title: '文件名称', dataIndex: 'name', ellipsis: true },
        { title: '用途', key: 'purpose' },
        { title: '格式', key: 'format' },
        { title: '时长', key: 'duration', align: 'right' },
        { title: '文件ID', dataIndex: 'fileId', width: 160, ellipsis: true },
        { title: '启用', key: 'enabled' },
        { title: '操作', key: 'action', width: 150 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasFilter = computed(
  () => Boolean(query.name.trim()) || query.purpose !== undefined || query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '语音文件暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有语音文件，换个条件再试'
      : '还没有语音文件，IVR 里的播报全靠它'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageVoiceFiles({ ...query })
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
  query.purpose = undefined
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
/** 文件ID 用字符串承载：雪花 ID 长度 ≥16 时是字符串，input-number 会丢精度 */
const form = reactive({
  name: '',
  fileIdText: '',
  duration: undefined as number | undefined,
  format: 'wav',
  purpose: 0,
  enabled: true
})

const uploading = ref(false)
const AUDIO_EXTENSIONS = ['wav', 'mp3', 'gsm', 'sln']
const MAX_AUDIO_SIZE = 20 * 1024 * 1024

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  Object.assign(form, { name: '', fileIdText: '', duration: undefined, format: 'wav', purpose: 0, enabled: true })
  formVisible.value = true
}

function openEdit(record: VoiceFile) {
  editingId.value = record.id ?? null
  resetFieldErrors()
  Object.assign(form, {
    name: record.name,
    fileIdText: record.fileId === undefined || record.fileId === null ? '' : String(record.fileId),
    duration: record.duration,
    format: record.format ?? 'wav',
    purpose: record.purpose ?? 0,
    enabled: record.enabled !== false
  })
  formVisible.value = true
}

function readAudioDuration(file: File) {
  return new Promise<number | undefined>((resolve) => {
    const objectUrl = URL.createObjectURL(file)
    const audio = new Audio()
    audio.onloadedmetadata = () => {
      const ms = Number.isFinite(audio.duration) && audio.duration > 0 ? Math.round(audio.duration * 1000) : undefined
      URL.revokeObjectURL(objectUrl)
      resolve(ms)
    }
    audio.onerror = () => {
      URL.revokeObjectURL(objectUrl)
      resolve(undefined)
    }
    audio.src = objectUrl
  })
}

/** 选择文件后直接上传到资源服务，回填文件ID/格式/时长，避免手工抄 ID 出错 */
async function handleBeforeUpload(file: File) {
  const ext = (file.name.split('.').pop() || '').toLowerCase()
  if (!AUDIO_EXTENSIONS.includes(ext)) {
    message.warning(`只支持 ${AUDIO_EXTENSIONS.join(' / ')} 格式的音频`)
    return false
  }
  if (file.size > MAX_AUDIO_SIZE) {
    message.warning('音频不能超过 20 MB')
    return false
  }
  uploading.value = true
  try {
    const fileId = await uploadVoiceAudio(file)
    if (!fileId) {
      message.error('文件服务没有返回文件ID')
      return false
    }
    form.fileIdText = String(fileId)
    form.format = ext
    if (!form.name.trim()) form.name = file.name.replace(/\.\w+$/, '')
    const duration = await readAudioDuration(file)
    if (duration) form.duration = duration
    message.success('音频已上传，保存后即可试听')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    uploading.value = false
  }
  // 阻止 a-upload 自行再发一次请求
  return false
}

const previewVisible = ref(false)
const previewLoading = ref(false)
const previewUrl = ref('')
const previewTitle = ref('')

async function preview(record: VoiceFile) {
  if (!record.fileId) {
    message.warning('该语音还没有文件 ID')
    return
  }
  previewTitle.value = record.name
  previewUrl.value = ''
  previewVisible.value = true
  previewLoading.value = true
  try {
    const res = await getVoiceFileUrl(record.fileId)
    if (res.data) {
      previewUrl.value = res.data
    } else {
      message.warning('文件服务未返回可访问地址')
      previewVisible.value = false
    }
  } catch (e) {
    message.error(getErrorMessage(e))
    previewVisible.value = false
  } finally {
    previewLoading.value = false
  }
}

async function submit() {
  if (!form.name?.trim()) return failField('name', '文件名称不能为空')
  if (!form.fileIdText.trim()) return failField('fileIdText', '文件ID不能为空，请先上传音频')
  resetFieldErrors()
  formLoading.value = true
  const payload: VoiceFile = {
    name: form.name.trim(),
    fileId: form.fileIdText.trim(),
    duration: form.duration,
    format: form.format,
    purpose: form.purpose,
    enabled: form.enabled
  }
  try {
    if (editingId.value) {
      await updateVoiceFile({ ...payload, id: editingId.value })
    } else {
      await createVoiceFile(payload)
    }
    message.success(editingId.value ? '已更新' : '已新增')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function toggle(record: VoiceFile, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeVoiceFileEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchList()
      return
    }
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemove(record: VoiceFile) {
  confirmAction({
    title: '删除语音文件',
    okText: '删除',
    content: `确认删除「${record.name}」？仍被路由或技能组引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeVoiceFile(record.id as number)
        message.success(`已删除语音文件 ${record.name}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function purposeLabel(value?: number) {
  return VOICE_PURPOSE_OPTIONS.find((item) => item.value === value)?.label ?? '通用'
}

const synthVisible = ref(false)
const synthLoading = ref(false)
const MAX_SYNTH_TEXT = 500
const synthForm = reactive({
  text: '',
  name: '',
  purpose: 0,
  model: '',
  voice: '',
  sampleRate: 8000
})

function openSynth() {
  resetFieldErrors()
  Object.assign(synthForm, { text: '', name: '', purpose: 0, model: '', voice: '', sampleRate: 8000 })
  synthVisible.value = true
}

async function submitSynth() {
  const text = synthForm.text.trim()
  if (!text) return failField('synthText', '合成文本不能为空')
  if (text.length > MAX_SYNTH_TEXT) return failField('synthText', `合成文本最长 ${MAX_SYNTH_TEXT} 字`)
  resetFieldErrors()
  synthLoading.value = true
  try {
    await pregenerateVoice({
      text,
      name: synthForm.name.trim() || undefined,
      purpose: synthForm.purpose,
      model: synthForm.model.trim() || undefined,
      voice: synthForm.voice.trim() || undefined,
      sampleRate: synthForm.sampleRate
    })
    message.success('已合成并加入语音库')
    synthVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    synthLoading.value = false
  }
}

/* ------------------------------- 批量合成 ------------------------------- */
const batchVisible = ref(false)
const batchLoading = ref(false)
/** 与后端 MAX_BATCH_SIZE 对齐，超过会被后端直接拒绝 */
const MAX_BATCH_LINES = 20
const batchText = ref('')
const batchForm = reactive({
  purpose: 0,
  model: '',
  voice: '',
  sampleRate: 8000
})
/** 提交后拿到批次ID（雪花 ID 字符串）：非空表示弹层切入进度视图，合成在后台跑 */
const batchTaskId = ref<string | null>(null)
const batchTask = ref<TtsPregenTask | null>(null)
const batchRetrying = ref(false)
let batchTimer: ReturnType<typeof setInterval> | undefined

/** 已出结果的条目占比：成功 + 失败都算推进，执行中/待处理不算 */
const batchProgress = computed(() => {
  const task = batchTask.value
  if (!task || !task.totalCount) return 0
  return Math.round(((task.successCount + task.failedCount) / task.totalCount) * 100)
})

const batchColumns = [
  // key 只是列标识，取值必须写 dataIndex，否则序号列渲染为空
  { title: '序号', key: 'seq', dataIndex: 'seq', width: 64 },
  { title: '文本', key: 'content' },
  { title: '状态', key: 'status', width: 88 },
  { title: '结果/原因', key: 'result', width: 190 }
]

const BATCH_STATUS_TEXT: Record<number, string> = {
  0: '待处理',
  1: '执行中',
  2: '成功',
  3: '失败'
}

const BATCH_STATUS_COLOR: Record<number, string> = {
  0: 'default',
  1: 'processing',
  2: 'success',
  3: 'error'
}

function stopBatchPolling() {
  if (batchTimer !== undefined) {
    clearInterval(batchTimer)
    batchTimer = undefined
  }
}

function resetBatchState() {
  batchText.value = ''
  Object.assign(batchForm, { purpose: 0, model: '', voice: '', sampleRate: 8000 })
  batchTaskId.value = null
  batchTask.value = null
  batchPollCount = 0
  stopBatchPolling()
}

function openBatch() {
  resetFieldErrors()
  resetBatchState()
  batchVisible.value = true
}

function closeBatch() {
  batchVisible.value = false
  stopBatchPolling()
}

function parseBatchLines() {
  return batchText.value
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean)
}

/** 单轮轮询间隔 1.5s，最多 120 轮（约 3 分钟）：任务停滞时自动收尾，不永久空转 */
const BATCH_POLL_INTERVAL_MS = 1500
const MAX_BATCH_POLLS = 120
let batchPollCount = 0

/** 拉一次批次进度；任务终态（2 完成）或达到最大轮询次数后停轮询并刷新语音库列表 */
async function pollBatchTask(id: string) {
  try {
    const res = await fetchTtsPregenTask(id)
    batchTask.value = res.data ?? null
    batchPollCount += 1
    const task = batchTask.value
    if (task?.status === 2 || batchPollCount >= MAX_BATCH_POLLS) {
      stopBatchPolling()
      await fetchList()
      if (task?.status !== 2 && batchPollCount >= MAX_BATCH_POLLS) {
        failField('batchText', '合成任务超时未完成，请稍后在语音库中查看结果')
      }
    }
  } catch {
    // 轮询失败不打断用户：网络恢复后下一轮自然续上，终态仍会刷新列表
  }
}

function startBatchPolling(id: string) {
  stopBatchPolling()
  batchPollCount = 0
  void pollBatchTask(id)
  batchTimer = setInterval(() => void pollBatchTask(id), BATCH_POLL_INTERVAL_MS)
}

async function submitBatch() {
  const lines = parseBatchLines()
  if (!lines.length) return failField('batchText', '请至少填写一行合成文本')
  if (lines.length > MAX_BATCH_LINES) {
    return failField('batchText', `一次最多 ${MAX_BATCH_LINES} 条，当前 ${lines.length} 条`)
  }
  if (lines.some((line) => line.length > MAX_SYNTH_TEXT)) {
    return failField('batchText', `单条最长 ${MAX_SYNTH_TEXT} 字`)
  }
  resetFieldErrors()
  batchLoading.value = true
  try {
    const res = await pregenerateVoiceBatch(
      lines.map((text) => ({
        text,
        purpose: batchForm.purpose,
        model: batchForm.model.trim() || undefined,
        voice: batchForm.voice.trim() || undefined,
        sampleRate: batchForm.sampleRate
      }))
    )
    // 后端雪花 ID 以字符串下发，禁止再转 Number：超出 JS 安全整数会丢精度导致轮询查无批次
    const taskId = res.data
    if (typeof taskId !== 'string' || !taskId.trim()) throw new Error('后端未返回批次ID')
    batchTaskId.value = taskId
    batchTask.value = null
    startBatchPolling(taskId)
    message.success(`已提交 ${lines.length} 条，正在后台合成`)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    batchLoading.value = false
  }
}

/** 只重跑失败条目；由后端把失败项放回待处理，已成功的不动 */
async function retryFailed() {
  if (!batchTaskId.value) return
  batchRetrying.value = true
  try {
    await retryTtsPregenFailed(batchTaskId.value)
    message.success('已重新提交失败项')
    startBatchPolling(batchTaskId.value)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    batchRetrying.value = false
  }
}

function formatDuration(value?: number) {
  if (value === undefined || value === null) return '—'
  const seconds = Math.round(value / 1000)
  const min = Math.floor(seconds / 60)
  const sec = seconds % 60
  return min > 0 ? `${min}分${sec}秒` : `${sec}秒`
}

onMounted(fetchList)
onUnmounted(stopBatchPolling)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <a-tooltip title="语音文件只登记元数据，音频本体存放在文件服务（fileId 对应 tb_resource_file）。放音链路按用途取用：排队音给队列、转坐席音给转接提示、IVR 放音给流程节点。">
            <a-button v-if="!isMobile" type="text" aria-label="语音文件说明">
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
            <span class="xf-field__label">文件名称</span>
            <a-input class="xf-w-180" v-model:value="query.name" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">用途</span>
            <a-select class="xf-w-140"
              v-model:value="query.purpose"
              allow-clear
              placeholder="全部"
              :options="VOICE_PURPOSE_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-130"
              v-model:value="query.enabled"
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
          <a-button @click="openSynth">
            <SoundOutlined />
            {{ isMobile ? '合成' : 'TTS 合成' }}
          </a-button>
          <a-button @click="openBatch">{{ isMobile ? '批量' : '批量合成' }}</a-button>
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建语音文件' }}
          </a-button>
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
          <template v-if="column.key === 'purpose'">
            <a-tag>{{ purposeLabel(record.purpose) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'format'">
            {{ record.format ? record.format.toUpperCase() : '—' }}
          </template>
          <template v-else-if="column.key === 'duration'">
            {{ formatDuration(record.duration) }}
          </template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch
              :checked="record.enabled !== false"
              checked-children="启用"
              un-checked-children="停用"
              size="small"
              @change="(checked: boolean) => toggle(record, checked)"
            />
          </template>
          <template v-else-if="column.key === 'action'">
            <div class="action-cell">
              <a @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item v-if="record.fileId" key="preview" @click="preview(record)">试听</a-menu-item>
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
              <a-button v-else type="primary" @click="openCreate">上传语音</a-button>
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
                <div class="xf-mcard__sub">{{ purposeLabel(item.purpose) }} · {{ item.format ? item.format.toUpperCase() : '—' }}</div>
              </div>
              <a-switch
                :checked="item.enabled !== false"
                checked-children="启用"
                un-checked-children="停用"
                size="small"
                @change="(checked: boolean) => toggle(item, checked)"
              />
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>时长</label>
                <span>{{ formatDuration(item.duration) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>文件ID</label>
                <span>{{ item.fileId || '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item v-if="item.fileId" key="preview" @click="preview(item)">试听</a-menu-item>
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
      v-model:open="formVisible"
      :title="editingId ? '编辑语音文件' : '新建语音文件'"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="文件名称"
              required
              :validate-status="fieldStatus('name')"
              :help="fieldHelp('name')"
            >
              <a-input v-model:value="form.name" placeholder="如 欢迎语-中文女声" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="用途">
              <a-select v-model:value="form.purpose" :options="VOICE_PURPOSE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="音频文件"
              required
              :validate-status="fieldStatus('fileIdText')"
              :help="fieldHelp('fileIdText')"
            >
              <a-space class="xf-w-full" direction="vertical">
                <a-upload
                  :show-upload-list="false"
                  :before-upload="handleBeforeUpload"
                  accept=".wav,.mp3,.gsm,.sln"
                  :disabled="uploading"
                >
                  <a-button :loading="uploading">
                    <UploadOutlined />
                    上传音频
                  </a-button>
                </a-upload>
                <a-input v-model:value="form.fileIdText" placeholder="上传后自动回填，也可手填文件记录ID" />
                <div class="hint">上传走底座文件服务，20 MB 以内，wav/mp3/gsm/sln</div>
              </a-space>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="格式">
              <a-select v-model:value="form.format" :options="VOICE_FORMAT_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="时长（毫秒）">
              <a-input-number class="xf-w-full" v-model:value="form.duration" :min="0" :precision="0" />
              <div class="hint">留空表示未知，排队音建议填写用于估算等待时长</div>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="previewVisible"
      :title="previewTitle"
      :footer="null"
      width="480px"
      @cancel="previewUrl = ''"
    >
      <a-spin :spinning="previewLoading">
        <audio class="xf-w-full" v-if="previewUrl" :src="previewUrl" controls autoplay />
        <p v-else class="hint">正在获取音频地址…</p>
      </a-spin>
    </a-modal>

    <a-modal
      v-model:open="synthVisible"
      title="TTS 预生成"
      :confirm-loading="synthLoading"
      width="640px"
      ok-text="开始合成"
      @ok="submitSynth"
    >
      <a-form layout="vertical">
        <a-form-item
          label="合成文本"
          required
          :validate-status="fieldStatus('synthText')"
          :help="fieldHelp('synthText')"
        >
          <a-textarea
            v-model:value="synthForm.text"
            :rows="4"
            :maxlength="MAX_SYNTH_TEXT"
            show-count
            placeholder="如：您好，欢迎致电，请稍候"
          />
          <div class="hint">离线合成后自动封装成 wav 入库，IVR 流程节点填 voice:&lt;返回的ID&gt; 即可引用</div>
        </a-form-item>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="文件名称">
              <a-input v-model:value="synthForm.name" placeholder="留空自动生成" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="用途">
              <a-select v-model:value="synthForm.purpose" :options="VOICE_PURPOSE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="模型">
              <a-input v-model:value="synthForm.model" placeholder="缺省 cosyvoice-v3-flash" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="音色">
              <a-input v-model:value="synthForm.voice" placeholder="缺省 longanyang" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="采样率">
              <a-select
                v-model:value="synthForm.sampleRate"
                :options="[
                  { label: '8000 Hz（电话）', value: 8000 },
                  { label: '16000 Hz', value: 16000 },
                  { label: '24000 Hz', value: 24000 }
                ]"
              />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="batchVisible"
      title="批量 TTS 预生成"
      :confirm-loading="batchLoading"
      width="640px"
      :ok-text="batchTaskId ? '关闭' : '开始合成'"
      @ok="batchTaskId ? closeBatch() : submitBatch()"
    >
      <!-- 提交前：录入文本与参数 -->
      <a-form v-if="!batchTaskId" layout="vertical">
        <a-form-item
          label="合成文本（每行一条）"
          required
          :validate-status="fieldStatus('batchText')"
          :help="fieldHelp('batchText')"
        >
          <a-textarea
            v-model:value="batchText"
            :rows="8"
            placeholder="每行一条，如：&#10;您好，欢迎致电&#10;请稍候，马上为您转接"
          />
          <div class="hint">最多 {{ MAX_BATCH_LINES }} 条；提交后在后台逐条合成，成功直接进语音库</div>
        </a-form-item>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="用途">
              <a-select v-model:value="batchForm.purpose" :options="VOICE_PURPOSE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="模型">
              <a-input v-model:value="batchForm.model" placeholder="缺省 cosyvoice-v3-flash" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="音色">
              <a-input v-model:value="batchForm.voice" placeholder="缺省 longanyang" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="采样率">
              <a-select
                v-model:value="batchForm.sampleRate"
                :options="[
                  { label: '8000 Hz（电话）', value: 8000 },
                  { label: '16000 Hz', value: 16000 },
                  { label: '24000 Hz', value: 24000 }
                ]"
              />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
      <!-- 提交后：进度 + 失败明细 + 重试 -->
      <div v-else class="batch-progress">
        <template v-if="batchTask">
          <a-progress
            :percent="batchProgress"
            :status="batchTask.status === 2 ? (batchTask.failedCount > 0 ? 'exception' : 'success') : 'active'"
          />
          <div class="batch-progress__summary">
            共 {{ batchTask.totalCount }} 条 · 成功 {{ batchTask.successCount }} 条 · 失败 {{ batchTask.failedCount }} 条
          </div>
          <a-table
            class="batch-progress__table"
            size="small"
            row-key="seq"
            :columns="batchColumns"
            :data-source="batchTask.items"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'content'">
                <a-tooltip v-if="record.content" :title="record.content">
                  <span class="batch-content">{{ record.content }}</span>
                </a-tooltip>
              </template>
              <template v-else-if="column.key === 'status'">
                <a-tag :color="BATCH_STATUS_COLOR[record.status]">{{ BATCH_STATUS_TEXT[record.status] ?? '未知' }}</a-tag>
              </template>
              <template v-else-if="column.key === 'result'">
                <span v-if="record.voiceName" class="batch-result">{{ record.voiceName }}</span>
                <span v-else-if="record.status === 3" class="danger-link">{{ record.errorMessage || '合成失败' }}</span>
                <span v-else>—</span>
              </template>
            </template>
          </a-table>
          <div v-if="batchTask.status === 2 && batchTask.failedCount > 0" class="batch-progress__footer">
            <a-button :loading="batchRetrying" @click="retryFailed">重试失败项</a-button>
            <span class="hint">仅重跑失败条目，已成功的不动</span>
          </div>
        </template>
        <div v-else class="hint">正在获取批次进度…</div>
      </div>
    </a-modal>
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

.batch-progress {
  &__summary {
    margin-bottom: var(--xf-gap-xs);
    font-size: var(--xf-font-sm);
    color: var(--xf-text-2);
  }

  &__table {
    margin-bottom: var(--xf-gap-xs);
  }

  &__footer {
    display: flex;
    align-items: center;
    gap: var(--xf-gap-xs);
  }
}

.batch-content,
.batch-result {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.batch-result {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.hint {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  line-height: 1.6;
  color: var(--xf-text-3);
}
</style>
