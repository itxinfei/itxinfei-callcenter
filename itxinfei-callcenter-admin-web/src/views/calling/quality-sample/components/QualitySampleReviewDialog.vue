<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  reviewQualitySampleItem,
  type QualityReviewPayload,
  type QualitySampleItem
} from '@/apis/quality'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { getUser } from '@/utils/auth'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { reviewRows } from './quality-shared'

const props = defineProps<{
  open: boolean
  item: QualitySampleItem | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'submitted'): void
}>()

const { fail, reset: resetFieldErrors, help } = useFieldErrors()

const reviewLoading = ref(false)
const reviewForm = reactive({
  scoreService: 16,
  scoreBusiness: 16,
  scoreStandard: 16,
  scoreEmotion: 16,
  scoreRecord: 16,
  reviewer: '',
  comment: ''
})

/** 每次打开按当前行预填：默认 AI 原分，复核人取登录人；填过意见的带回来 */
function resetForm() {
  resetFieldErrors()
  const item = props.item
  reviewForm.scoreService = Number(item?.scoreService ?? 16)
  reviewForm.scoreBusiness = Number(item?.scoreBusiness ?? 16)
  reviewForm.scoreStandard = Number(item?.scoreStandard ?? 16)
  reviewForm.scoreEmotion = Number(item?.scoreEmotion ?? 16)
  reviewForm.scoreRecord = Number(item?.scoreRecord ?? 16)
  reviewForm.reviewer = getUser()?.userName || getUser()?.loginId || ''
  reviewForm.comment = item?.reviewComment ?? ''
}

watch(
  () => props.open,
  (open) => {
    if (open) resetForm()
  }
)

function validateReview() {
  for (const row of reviewRows) {
    const value = Number(reviewForm[row.field])
    if (Number.isNaN(value) || value < 0 || value > 20) {
      return fail('score', `「${row.label}」得分需在 0-20 之间`)
    }
  }
  if (!reviewForm.reviewer.trim()) return fail('reviewer', '请填写复核人')
  return false
}

async function submitReview() {
  const item = props.item
  if (!item?.id) return
  if (validateReview()) return
  resetFieldErrors()
  reviewLoading.value = true
  try {
    const payload: QualityReviewPayload = {
      scoreService: Number(reviewForm.scoreService),
      scoreBusiness: Number(reviewForm.scoreBusiness),
      scoreStandard: Number(reviewForm.scoreStandard),
      scoreEmotion: Number(reviewForm.scoreEmotion),
      scoreRecord: Number(reviewForm.scoreRecord),
      reviewer: reviewForm.reviewer.trim(),
      comment: reviewForm.comment.trim()
    }
    await reviewQualitySampleItem(item.id as Id, payload)
    message.success('复核已提交')
    emit('update:open', false)
    emit('submitted')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    reviewLoading.value = false
  }
}

const reviewVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="reviewVisible" title="复核改分" width="640px">
    <el-form label-position="top">
      <div class="review-head">
        正在复核通话 {{ item?.callId }}（原总分 {{ item?.totalScore ?? '—' }}）
      </div>
      <div class="review-grid" :class="{ 'has-error': !!help('score') }">
        <div v-for="row in reviewRows" :key="row.field" class="review-row">
          <span class="review-row__label">{{ row.label }}</span>
          <el-input-number v-model="reviewForm[row.field]" :min="0" :max="20" :precision="0" class="xf-w-90" />
        </div>
      </div>
      <div v-if="help('score')" class="field-help">{{ help('score') }}</div>
      <el-form-item label="复核人" required :error="help('reviewer')">
        <el-input v-model="reviewForm.reviewer" :maxlength="64" placeholder="默认当前登录人" />
      </el-form-item>
      <el-form-item label="复核意见">
        <el-input type="textarea" v-model="reviewForm.comment" :rows="3" :maxlength="200" placeholder="改分依据、是否维持原判" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="reviewVisible = false">取消</el-button>
      <el-button type="primary" :loading="reviewLoading" @click="submitReview">复核</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './quality-shared.less';
</style>
