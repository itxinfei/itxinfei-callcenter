<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { reviewQualityAppeal, type QualityAppeal } from '@/apis/quality'
import { getErrorMessage } from '@/utils/error'
import { getUser } from '@/utils/auth'

const props = defineProps<{
  open: boolean
  /** 被复核的申诉记录；null 时弹窗不会打开 */
  record?: QualityAppeal | null
}>()
const emit = defineEmits<{
  'update:open': [value: boolean]
  /** 复核完成：父页刷新列表，抽屉开着会同步刷新 */
  reviewed: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const submitting = ref(false)
const pass = ref(true)
const reply = ref('')
const score = ref<number | undefined>(undefined)

watch(
  () => props.open,
  (value) => {
    if (!value) return
    pass.value = true
    reply.value = ''
    score.value = props.record?.originalScore
  },
  { immediate: true }
)

async function submitReview() {
  const current = props.record
  if (!current) return
  const approved = pass.value
  if (!approved && !reply.value.trim()) {
    message.warning('驳回时必须给坐席一个说法')
    return
  }
  if (approved && score.value != null) {
    const nextScore = Number(score.value)
    if (!Number.isInteger(nextScore) || nextScore < 0 || nextScore > 100) {
      message.warning('修正总分需为 0-100 的整数')
      return
    }
  }
  submitting.value = true
  try {
    const reviewer = getUser()?.userName || getUser()?.loginId || ''
    await reviewQualityAppeal(current.id, {
      pass: approved,
      reply: reply.value.trim(),
      revisedScore: approved ? (score.value == null ? undefined : Number(score.value)) : undefined,
      reviewer
    })
    message.success(approved ? '已通过，按修正分完成改判' : '已驳回并回复坐席')
    visible.value = false
    emit('reviewed')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    submitting.value = false
  }
}
</script>

<template>
<el-dialog
 v-model="visible"
 title="        复核质检申诉"
 width="640px"


>
  <div v-if="record" class="call-summary">
    <div class="call-summary__row">
      <span>客户号码</span><b>{{ record.phone || '—' }}</b>
      <span>原总分</span><b>{{ record.originalScore ?? '—' }}</b>
    </div>
    <div class="appeal-reason">{{ record.reason }}</div>
  </div>
  <el-form label-position="top">
    <el-form-item label="复核结论">
      <el-radio-group v-model="pass">
        <el-radio :value="true">通过</el-radio>
        <el-radio :value="false">驳回</el-radio>
      </el-radio-group>
    </el-form-item>
    <el-form-item v-if="pass" label="修正总分">
      <el-input-number v-model="score" :min="0" :max="100" :precision="0" class="xf-w-130" />
      <div class="setting-hint">留空表示只确认采纳、不改原评分；填写则按当前评分规则重算等级。</div>
    </el-form-item>
    <el-form-item :label="pass ? '复核回复（选填）' : '驳回原因'" required>
      <el-input type="textarea"
 v-model="reply"
        :rows="3"
        :maxlength="500"
 show-word-limit
        :placeholder="pass ? '给坐席一个说明' : '必须说清不采纳的原因'"
      />
    </el-form-item>
  </el-form>
<template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submitReview">{{ pass ? '通过并按修正分改判' : '驳回' }}</el-button>
    </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './quality-overlay.less';

.appeal-reason {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
  line-height: 1.6;
  white-space: pre-wrap;
}
</style>
