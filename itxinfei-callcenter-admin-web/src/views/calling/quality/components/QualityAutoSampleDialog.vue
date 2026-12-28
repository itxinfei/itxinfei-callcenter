<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { autoInspectQuality } from '@/apis/quality'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{
  'update:open': [value: boolean]
  /** 打分完成：父页刷新列表与汇总 */
  done: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const loading = ref(false)
const callId = ref('')

watch(
  () => props.open,
  (value) => {
    if (!value) return
    callId.value = ''
  },
  { immediate: true }
)

async function submitAuto() {
  const id = callId.value.trim()
  if (!id || !/^\d+$/.test(id)) {
    message.warning('请填写数字形式的通话记录ID')
    return
  }
  loading.value = true
  try {
    const res = await autoInspectQuality(id)
    message.success(`AI 质检完成：总分 ${res.data?.totalScore ?? 0}`)
    visible.value = false
    emit('done')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}
</script>

<template>
<el-dialog
 v-model="visible"
 title=" AI 质检"
 width="480px"


>
  <el-form label-position="top">
    <el-form-item label="通话记录ID" required>
      <el-input v-model="callId" placeholder="如 2125927000000000001" />
    </el-form-item>
    <div class="setting-hint">按「质检设置」里选定的模型给这通电话打分，只读已有对话文本，不覆盖人工质检结果。</div>
  </el-form>
<template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="loading" @click="submitAuto">开始质检</el-button>
    </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './quality-overlay.less';
</style>
