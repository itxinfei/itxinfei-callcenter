<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { submitQualityAppeal, type QualityInspect } from '@/apis/quality'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  /** 被申诉的质检记录；null 时弹窗不会打开 */
  target?: QualityInspect | null
}>()
const emit = defineEmits<{
  'update:open': [value: boolean]
  /** 提交成功：父页刷新列表，抽屉开着会同步刷新 */
  submitted: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const submitting = ref(false)
const reason = ref('')

watch(
  () => props.open,
  (value) => {
    if (!value) return
    reason.value = ''
  },
  { immediate: true }
)

async function submitAppeal() {
  if (!reason.value.trim()) {
    message.warning('请填写申诉理由')
    return
  }
  const targetId = props.target?.id
  if (!targetId) {
    message.warning('申诉目标记录不存在，请重新选择')
    return
  }
  submitting.value = true
  try {
    await submitQualityAppeal(targetId, reason.value.trim())
    message.success('申诉已提交，等复核结果')
    visible.value = false
    emit('submitted')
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
 title="提交质检申诉"
 width="480px"


>
  <div v-if="target" class="call-summary">
    <div class="call-summary__row">
      <span>客户号码</span><b>{{ target.phone || '—' }}</b>
      <span>分机</span><b>{{ target.extension || '—' }}</b>
      <span>原总分</span><b>{{ target.totalScore ?? '—' }}</b>
    </div>
  </div>
  <el-form label-position="top">
    <el-form-item label="申诉理由" required>
      <el-input type="textarea"
 v-model="reason"
        :rows="4"
        :maxlength="500"
 show-word-limit
 placeholder="说明哪一项评分与实际不符、依据是什么"
      />
    </el-form-item>
  </el-form>
<template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submitAppeal">申诉</el-button>
    </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './quality-overlay.less';
</style>
