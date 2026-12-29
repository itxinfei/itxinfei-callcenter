<script setup lang="ts">
import { computed, onUnmounted, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  VOICE_PURPOSE_OPTIONS,
  fetchTtsPregenTask,
  pregenerateVoiceBatch,
  retryTtsPregenFailed,
  type TtsPregenTask
} from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { xfTagType } from '@/consts/status'

const props = defineProps<{
  open: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  /** 批次进入终态或超时收尾：父页刷新语音库列表 */
  (e: 'submitted'): void
}>()

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

const batchLoading = ref(false)
/** 与后端 MAX_BATCH_SIZE 对齐，超过会被后端直接拒绝 */
const MAX_BATCH_LINES = 20
const MAX_SYNTH_TEXT = 500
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

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    resetBatchState()
  }
)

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

function closeBatch() {
  visible.value = false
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
      emit('submitted')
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

onUnmounted(stopBatchPolling)
</script>

<template>
  <el-dialog
 v-model="visible"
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
            :percentage="batchProgress"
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
        <el-tooltip v-if="row.content" :content="row.content">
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
          <el-button @click="visible = false">取消</el-button>
          <el-button type="primary" :loading="batchLoading" @click="batchTaskId ? closeBatch() : submitBatch()">{{ batchTaskId ? '关闭' : '开始合成' }}</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './voice-shared.less';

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
</style>
