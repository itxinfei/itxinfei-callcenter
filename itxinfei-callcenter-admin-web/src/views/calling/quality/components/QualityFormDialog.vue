<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  QUALITY_LEVEL_COLORS,
  QUALITY_LEVEL_LABELS,
  createQuality,
  getQuality,
  rulesMaxTotal,
  scoreLevelByRules,
  updateQuality,
  type QualityInspect,
  type QualityRules
} from '@/apis/quality'
import { getCdrDetail, getCdrRecording, type CdrDetail } from '@/apis/cdr'
import { getErrorMessage } from '@/utils/error'
import { getUser } from '@/utils/auth'
import type { Id } from '@/apis/types'
import { xfTagType } from '@/consts/status'
import { formatTime } from './quality-shared'

const props = defineProps<{
  open: boolean
  /** null 表示新建；有值表示编辑该条质检 */
  editingId?: Id | null
  /** 评分规则来自父页（后台设置），满分与等级线跟着设置走 */
  rules: QualityRules
}>()
const emit = defineEmits<{
  'update:open': [value: boolean]
  /** 保存成功：父页刷新列表与汇总 */
  saved: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const formLoading = ref(false)
const callLoading = ref(false)
const callSummary = ref<CdrDetail | null>(null)
const recordingUrl = ref('')
const form = reactive({
  callId: '',
  scoreService: 16,
  scoreBusiness: 16,
  scoreStandard: 16,
  scoreEmotion: 16,
  scoreRecord: 16,
  inspector: '',
  comment: ''
})

// ── 评分规则：维度名称/满分/等级线都从后台设置读，人工打分表单跟着规则走 ──
const SCORE_FIELDS = ['scoreService', 'scoreBusiness', 'scoreStandard', 'scoreEmotion', 'scoreRecord'] as const
const scoreRows = computed(() =>
  props.rules.dimensions.map((dim, index) => ({
    field: SCORE_FIELDS[index],
    label: dim.name,
    hint: dim.hint,
    max: dim.max
  }))
)
const rulesMax = computed(() => rulesMaxTotal(props.rules))

const totalScore = computed(
  () =>
    Number(form.scoreService || 0) +
    Number(form.scoreBusiness || 0) +
    Number(form.scoreStandard || 0) +
    Number(form.scoreEmotion || 0) +
    Number(form.scoreRecord || 0)
)

const previewLevel = computed(() => scoreLevelByRules(totalScore.value, props.rules))

function resetForm() {
  form.callId = ''
  form.scoreService = Math.round(props.rules.dimensions[0].max * 0.8)
  form.scoreBusiness = Math.round(props.rules.dimensions[1].max * 0.8)
  form.scoreStandard = Math.round(props.rules.dimensions[2].max * 0.8)
  form.scoreEmotion = Math.round(props.rules.dimensions[3].max * 0.8)
  form.scoreRecord = Math.round(props.rules.dimensions[4].max * 0.8)
  form.inspector = getUser()?.userName || getUser()?.loginId || ''
  form.comment = ''
  callSummary.value = null
  recordingUrl.value = ''
}

/** 读通话摘要与录音地址；录音缺失时只给提示，不挡质检填写 */
async function loadCall(callId: string) {
  if (!callId) {
    message.warning('先填写通话记录ID')
    return
  }
  callLoading.value = true
  callSummary.value = null
  recordingUrl.value = ''
  try {
    const res = await getCdrDetail(callId)
    callSummary.value = res.data ?? null
    if (res.data?.fileId) {
      try {
        const rec = await getCdrRecording(callId)
        recordingUrl.value = rec.data?.url ?? ''
      } catch (e) {
        recordingUrl.value = ''
      }
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    callLoading.value = false
  }
}

function validateForm() {
  if (!form.callId.trim()) return '请填写通话记录ID'
  if (!/^\d+$/.test(form.callId.trim())) return '通话记录ID 只能是数字'
  for (const dim of scoreRows.value) {
    const value = Number(form[dim.field])
    if (Number.isNaN(value) || value < 0 || value > dim.max) {
      return `「${dim.label}」得分需在 0-${dim.max} 之间`
    }
  }
  return ''
}

async function submit() {
  const error = validateForm()
  if (error) {
    message.warning(error)
    return
  }
  if (!callSummary.value) {
    message.warning('请先点“读取通话”确认这通电话存在')
    return
  }
  formLoading.value = true
  try {
    const payload: QualityInspect = {
      callId: form.callId.trim(),
      scoreService: Number(form.scoreService),
      scoreBusiness: Number(form.scoreBusiness),
      scoreStandard: Number(form.scoreStandard),
      scoreEmotion: Number(form.scoreEmotion),
      scoreRecord: Number(form.scoreRecord),
      inspector: form.inspector.trim(),
      comment: form.comment.trim()
    }
    if (props.editingId) {
      payload.id = props.editingId
      await updateQuality(payload)
      message.success('质检已更新')
    } else {
      await createQuality(payload)
      message.success('质检已提交')
    }
    visible.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

watch(
  () => props.open,
  async (value) => {
    if (!value) return
    resetForm()
    const id = props.editingId
    if (!id) return
    try {
      const res = await getQuality(id)
      const detail = res.data
      if (detail) {
        form.callId = String(detail.callId)
        form.scoreService = Number(detail.scoreService ?? 0)
        form.scoreBusiness = Number(detail.scoreBusiness ?? 0)
        form.scoreStandard = Number(detail.scoreStandard ?? 0)
        form.scoreEmotion = Number(detail.scoreEmotion ?? 0)
        form.scoreRecord = Number(detail.scoreRecord ?? 0)
        form.inspector = detail.inspector ?? ''
        form.comment = detail.comment ?? ''
        callSummary.value = {
          id: String(detail.callId),
          phone: detail.phone,
          extension: detail.extension,
          callTime: detail.callTime,
          fileId: detail.fileId
        } as CdrDetail
        if (detail.fileId) {
          const rec = await getCdrRecording(String(detail.callId)).catch(() => null)
          recordingUrl.value = rec?.data?.url ?? ''
        }
      }
    } catch (e) {
      message.error(getErrorMessage(e))
    }
  },
  { immediate: true }
)
</script>

<template>
<el-dialog
 v-model="visible"
  :title="editingId ? '编辑质检' : '新建质检'"
 width="640px"


>
  <el-form label-position="top">
    <el-row :gutter="16">
      <el-col :span="14">
        <el-form-item label="通话记录ID" required>
          <el-input
 v-model="form.callId"
            :disabled="!!editingId"
 placeholder="如 112355269826000148"
          >
            <template #addonAfter>
              <a class="read-call" @click="loadCall(form.callId.trim())">
                {{ callLoading ? '读取中' : '读取通话' }}
              </a>
            </template>
          </el-input>
        </el-form-item>
      </el-col>
      <el-col :span="10">
        <el-form-item label="质检人">
          <el-input v-model="form.inspector" placeholder="默认当前登录人" :maxlength="64" />
        </el-form-item>
      </el-col>
    </el-row>

    <div v-if="callSummary" class="call-summary">
      <div class="call-summary__row">
        <span>客户号码</span><b>{{ callSummary.phone || '—' }}</b>
        <span>分机</span><b>{{ callSummary.extension || '—' }}</b>
        <span>通话时间</span><b>{{ formatTime(callSummary.callTime) }}</b>
      </div>
      <div v-if="recordingUrl" class="call-summary__audio">
        <audio :src="recordingUrl" controls preload="none" />
      </div>
      <div v-else class="call-summary__tip">这通电话没有可用录音地址，仍可凭人工听记打分。</div>
    </div>

    <div class="score-grid">
      <div v-for="dim in scoreRows" :key="dim.field" class="score-item">
        <div class="score-item__label">
          {{ dim.label }}
          <small>{{ dim.hint }}</small>
        </div>
        <el-input-number class="xf-w-full" v-model="form[dim.field]" :min="0" :max="dim.max" :step="1" />
      </div>
    </div>

    <div class="score-total">
      总分 <b>{{ totalScore }}</b> / {{ rulesMax }}
      <el-tag :type="xfTagType(QUALITY_LEVEL_COLORS[previewLevel])" class="xf-ml-xs">
        {{ QUALITY_LEVEL_LABELS[previewLevel] }}
      </el-tag>
    </div>

    <el-form-item label="质检意见">
      <el-input type="textarea" v-model="form.comment" :rows="3" :maxlength="999" placeholder="扣分点、亮点、整改建议" />
    </el-form-item>
  </el-form>
<template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
    </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './quality-overlay.less';

.read-call {
  cursor: pointer;
}

.score-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap);
}

.score-item__label {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: var(--xf-font-sm);
  margin-bottom: var(--xf-gap-xs);
}

.score-item__label small {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.score-total {
  padding: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-primary-tint);
  font-size: var(--xf-font);
}

.score-total b {
  font-size: var(--xf-font-lg);
  color: var(--xf-primary-ink);
}

@media (max-width: 900px) {
  .score-grid {
    grid-template-columns: 1fr;
  }
}
</style>
