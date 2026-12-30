<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { importOutboundPhones } from '@/apis/outbound'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  visible: boolean
  taskId?: string
  taskStatus?: number
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
  /** 导入成功后通知父级刷新号码与统计 */
  success: []
}>()

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

const importText = ref('')
const importParamsText = ref('')
const importing = ref(false)

function close() {
  emit('update:visible', false)
}

async function submitImport() {
  if (!props.taskId) return
  resetFieldErrors()
  if (!importText.value.trim()) {
    failField('importText', '请先粘贴号码')
    return
  }
  let params: Record<string, unknown> | null = null
  const text = importParamsText.value.trim()
  if (text) {
    try {
      const parsed = JSON.parse(text) as unknown
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        failField('importParamsText', '共享参数必须是 JSON 对象')
        return
      }
      params = parsed as Record<string, unknown>
    } catch {
      failField('importParamsText', '共享参数不是合法 JSON')
      return
    }
  }
  importing.value = true
  try {
    const res = await importOutboundPhones(props.taskId, importText.value, params)
    const result = res.data ?? { imported: 0, dncBlocked: 0, duplicateSkipped: 0 }
    if (result.imported > 0) {
      const parts = [`已导入 ${result.imported} 个号码`]
      if (result.dncBlocked > 0) parts.push(`禁呼剔除 ${result.dncBlocked}`)
      if (result.duplicateSkipped > 0) parts.push(`重复跳过 ${result.duplicateSkipped}`)
      message.success(parts.join('，'))
    } else if (result.dncBlocked > 0) {
      message.warning(`未导入：${result.dncBlocked} 个号码命中禁呼名单`)
    } else {
      message.warning('没有新增号码，可能全部与已有号码重复')
    }
    close()
    importText.value = ''
    importParamsText.value = ''
    emit('success')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    importing.value = false
  }
}

/** 只清行内校验提示（重新打开面板时） */
function clearErrors() {
  resetFieldErrors()
}

/** 抽屉每次打开时回到初始态：清空文本与行内提示 */
function reset() {
  resetFieldErrors()
  importText.value = ''
  importParamsText.value = ''
}

defineExpose({ clearErrors, reset })
</script>

<template>
  <div v-if="visible" class="import-panel">
    <el-alert
      v-if="taskStatus === 1"
      type="warning"
      show-icon
      title="任务进行中不能导入号码，请先暂停"
    />
    <el-form label-position="top">
      <el-form-item
        label="号码"
        :error="fieldHelp('importText')"
      >
        <el-input
          type="textarea"
          v-model="importText"
          :rows="4"
          placeholder="一行一个号码，也支持逗号/分号分隔；单次最多 5000 个，支持 5-11 位数字，可带 +86"
        />
      </el-form-item>
      <el-form-item
        label="整批共享参数（可选）"
        :error="fieldHelp('importParamsText')"
      >
        <el-input
          type="textarea"
          v-model="importParamsText"
          class="params"
          :rows="2"
          placeholder='JSON 对象，如 {"play":"您好","userId":"123"}'
        />
      </el-form-item>
    </el-form>
    <div class="import-actions">
      <el-button type="primary" :loading="importing" :disabled="taskStatus === 1" @click="submitImport">
        导入
      </el-button>
      <el-button @click="close">取消</el-button>
    </div>
  </div>
</template>

<style scoped lang="less">
.import-panel {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
  border: 1px solid var(--xf-border);

  .params {
    margin-top: var(--xf-gap-xs);
  }
}

.import-actions {
  display: flex;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
}
</style>
