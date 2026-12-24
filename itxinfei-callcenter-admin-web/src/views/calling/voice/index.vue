<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, QuestionFilled, Refresh, Headset, Upload } from '@element-plus/icons-vue'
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
import { xfTagType } from '@/consts/status'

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


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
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
  // 阻止 el-upload 走默认提交，文件已由 http-request 接管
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
          <el-tooltip content="语音文件只登记元数据，音频本体存放在文件服务（fileId 对应 tb_resource_file）。放音链路按用途取用：排队音给队列、转坐席音给转接提示、IVR 放音给流程节点。">
            <el-button v-if="!isMobile" type="text" aria-label="语音文件说明">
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
            <span class="xf-field__label">文件名称</span>
            <el-input class="xf-w-180" v-model="query.name" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">用途</span>
            <el-select class="xf-w-140"
 v-model="query.purpose"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in VOICE_PURPOSE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-130"
 v-model="query.enabled"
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
          <el-button @click="openSynth">
            <Headset />
            {{ isMobile ? '合成' : 'TTS 合成' }}
          </el-button>
          <el-button @click="openBatch">{{ isMobile ? '批量' : '批量合成' }}</el-button>
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建语音文件' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="文件名称" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="用途" width="90">
        <template #default="{ row }">
        <el-tag>{{ purposeLabel(row.purpose) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="时长" width="70" align="right">
        <template #default="{ row }">
        {{ formatDuration(row.duration) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="70">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggle(row, checked)"
        inline-prompt />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="140">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-if="row.fileId" key="preview" @click="preview(row)">试听</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="文件名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="用途">
        <template #default="{ row }">
        <el-tag>{{ purposeLabel(row.purpose) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="格式">
        <template #default="{ row }">
        {{ row.format ? row.format.toUpperCase() : '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="时长" align="right">
        <template #default="{ row }">
        {{ formatDuration(row.duration) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="fileId" label="文件ID" width="160" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggle(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-if="row.fileId" key="preview" @click="preview(row)">试听</el-dropdown-item>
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
        <el-button v-else type="primary" @click="openCreate">上传语音</el-button>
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
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ purposeLabel(item.purpose) }} · {{ item.format ? item.format.toUpperCase() : '—' }}</div>
              </div>
              <el-switch
                :model-value="item.enabled !== false"
 active-text="启用"
 inactive-text="停用"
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
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item v-if="item.fileId" key="preview" @click="preview(item)">试听</el-dropdown-item>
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
 v-model="formVisible"
      :title="editingId ? '编辑语音文件' : '新建语音文件'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="文件名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" placeholder="如 欢迎语-中文女声" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用途">
              <el-select v-model="form.purpose"  >
<el-option v-for="(opt, optIdx) in VOICE_PURPOSE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="音频文件"
 required
              
              :error="fieldHelp('fileIdText')"
            >
              <el-space class="xf-w-full" direction="vertical">
                <el-upload
                  :show-upload-list="false"
                  :before-upload="handleBeforeUpload"
 accept=".wav,.mp3,.gsm,.sln"
                  :disabled="uploading"
                >
                  <el-button :loading="uploading">
                    <Upload />
                    上传音频
                  </el-button>
                </el-upload>
                <el-input v-model="form.fileIdText" placeholder="上传后自动回填，也可手填文件记录ID" />
                <div class="hint">上传走底座文件服务，20 MB 以内，wav/mp3/gsm/sln</div>
              </el-space>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="格式">
              <el-select v-model="form.format"  >
<el-option v-for="(opt, optIdx) in VOICE_FORMAT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="时长（毫秒）">
              <el-input-number class="xf-w-full" v-model="form.duration" :min="0" :precision="0" />
              <div class="hint">留空表示未知，排队音建议填写用于估算等待时长</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
        <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="previewVisible"
      :title="previewTitle"
 width="480px"
      
    >
      <div class="xf-spin-box"  v-loading="previewLoading">
        <audio class="xf-w-full" v-if="previewUrl" :src="previewUrl" controls autoplay />
        <p v-else class="hint">正在获取音频地址…</p>
      </div>
    <template #footer>
          <el-button @click="previewUrl = ''">取消</el-button>
          <el-button type="primary">确定</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="synthVisible"
 title="TTS 预生成"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-form-item
 label="合成文本"
 required
          
          :error="fieldHelp('synthText')"
        >
          <el-input type="textarea"
 v-model="synthForm.text"
            :rows="4"
            :maxlength="MAX_SYNTH_TEXT"
 show-word-limit
 placeholder="如：您好，欢迎致电，请稍候"
          />
          <div class="hint">离线合成后自动封装成 wav 入库，IVR 流程节点填 voice:&lt;返回的ID&gt; 即可引用</div>
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="文件名称">
              <el-input v-model="synthForm.name" placeholder="留空自动生成" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用途">
              <el-select v-model="synthForm.purpose"  >
<el-option v-for="(opt, optIdx) in VOICE_PURPOSE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="模型">
              <el-input v-model="synthForm.model" placeholder="缺省 cosyvoice-v3-flash" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="音色">
              <el-input v-model="synthForm.voice" placeholder="缺省 longanyang" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="采样率">
              <el-select
 v-model="synthForm.sampleRate"
                
              >
<el-option v-for="(opt, optIdx) in [
                  { label: '8000 Hz（电话）', value: 8000 },
                  { label: '16000 Hz', value: 16000 },
                  { label: '24000 Hz', value: 24000 }
                ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="synthVisible = false">取消</el-button>
          <el-button type="primary" :loading="synthLoading" @click="submitSynth">开始合成</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="batchVisible"
 title="批量 TTS 预生成"
 width="640px"
      
      
    >
      <!-- 提交前：录入文本与参数 -->
      <el-form v-if="!batchTaskId" label-position="top">
        <el-form-item
 label="合成文本（每行一条）"
 required
          
          :error="fieldHelp('batchText')"
        >
          <el-input type="textarea"
 v-model="batchText"
            :rows="8"
 placeholder="每行一条，如：&#10;您好，欢迎致电&#10;请稍候，马上为您转接"
          />
          <div class="hint">最多 {{ MAX_BATCH_LINES }} 条；提交后在后台逐条合成，成功直接进语音库</div>
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="用途">
              <el-select v-model="batchForm.purpose"  >
<el-option v-for="(opt, optIdx) in VOICE_PURPOSE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="模型">
              <el-input v-model="batchForm.model" placeholder="缺省 cosyvoice-v3-flash" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="音色">
              <el-input v-model="batchForm.voice" placeholder="缺省 longanyang" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="采样率">
              <el-select
 v-model="batchForm.sampleRate"
                
              >
<el-option v-for="(opt, optIdx) in [
                  { label: '8000 Hz（电话）', value: 8000 },
                  { label: '16000 Hz', value: 16000 },
                  { label: '24000 Hz', value: 24000 }
                ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <!-- 提交后：进度 + 失败明细 + 重试 -->
      <div v-else class="batch-progress">
        <template v-if="batchTask">
          <el-progress
 percentage="batchProgress"
            :status="batchTask.status === 2 ? (batchTask.failedCount > 0 ? 'exception' : 'success') : 'active'"
          />
          <div class="batch-progress__summary">
            共 {{ batchTask.totalCount }} 条 · 成功 {{ batchTask.successCount }} 条 · 失败 {{ batchTask.failedCount }} 条
          </div>
          <el-table class="batch-progress__table" size="small" row-key="seq" :data="batchTask.items">
<el-table-column prop="seq" label="序号" width="64">
        </el-table-column>
        <el-table-column label="文本">
        <template #default="{ row }">
        <el-tooltip v-if="row.content" content="row.content">
        <span class="batch-content">{{ row.content }}</span>
        </el-tooltip>
        </template>
        </el-table-column>
        <el-table-column label="状态" width="88">
        <template #default="{ row }">
        <el-tag :type="xfTagType(BATCH_STATUS_COLOR[row.status])">{{ BATCH_STATUS_TEXT[row.status] ?? '未知' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column label="结果/原因" width="190">
        <template #default="{ row }">
        <span v-if="row.voiceName" class="batch-result">{{ row.voiceName }}</span>
        <span v-else-if="row.status === 3" class="danger-link">{{ row.errorMessage || '合成失败' }}</span>
        <span v-else>—</span>
        </template>
        </el-table-column>
      </el-table>
          <div v-if="batchTask.status === 2 && batchTask.failedCount > 0" class="batch-progress__footer">
            <el-button :loading="batchRetrying" @click="retryFailed">重试失败项</el-button>
            <span class="hint">仅重跑失败条目，已成功的不动</span>
          </div>
        </template>
        <div v-else class="hint">正在获取批次进度…</div>
      </div>
              <template #footer>
          <el-button @click="batchVisible = false">取消</el-button>
          <el-button type="primary" :loading="batchLoading" @click="batchTaskId ? closeBatch() : submitBatch()">{{ batchTaskId ? '关闭' : '开始合成' }}</el-button>
        </template>
</el-dialog>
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
