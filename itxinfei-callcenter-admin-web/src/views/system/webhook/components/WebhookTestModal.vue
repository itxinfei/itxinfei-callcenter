<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  WEBHOOK_CALLBACK_URL_HINT,
  WEBHOOK_EVENT_OPTIONS,
  testWebhook,
  type WebhookRecord,
  type WebhookTestResult
} from '@/apis/webhook'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  /** 行操作传入的订阅，用于预填地址与密钥 */
  target?: WebhookRecord | null
}>()
const emit = defineEmits<{
  'update:open': [value: boolean]
}>()

const visible = ref(false)
const testLoading = ref(false)
const testForm = reactive({
  url: '',
  secret: '',
  event: 'test'
})
const testResult = ref<WebhookTestResult | null>(null)

const EVENT_OPTIONS = [{ label: '测试事件（test）', value: 'test' }, ...WEBHOOK_EVENT_OPTIONS]

watch(
  () => props.open,
  (value) => {
    visible.value = value
    if (!value) return
    testForm.url = props.target?.url ?? ''
    testForm.secret = props.target?.secret ?? ''
    testForm.event = 'test'
    testResult.value = null
  },
  { immediate: true }
)

function close() {
  visible.value = false
  emit('update:open', false)
}

async function submitTest() {
  if (!/^https?:\/\/.+/i.test(testForm.url.trim())) {
    message.warning('请先填写以 http:// 或 https:// 开头的地址')
    return
  }
  testLoading.value = true
  testResult.value = null
  try {
    const result = await testWebhook({
      url: testForm.url.trim(),
      secret: testForm.secret.trim() || undefined,
      event: testForm.event
    })
    testResult.value = result.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    testLoading.value = false
  }
}
</script>

<template>
  <el-dialog
 v-model="visible"
 title="试推测试报文"
 width="480px"
    
    
    
    
  >
    <el-form label-position="top">
      <el-form-item label="目标地址" required>
        <el-input v-model="testForm.url" clearable :maxlength="255" :placeholder="WEBHOOK_CALLBACK_URL_HINT" />
      </el-form-item>
      <el-form-item label="签名密钥">
        <el-input v-model="testForm.secret" type="password" show-password clearable :maxlength="128" placeholder="留空则不签名" autocomplete="new-password" />
      </el-form-item>
      <el-form-item label="事件类型">
        <el-select v-model="testForm.event"  >
<el-option v-for="(opt, optIdx) in EVENT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
      </el-form-item>
      <div v-if="testResult" class="test-result" :class="testResult.success ? 'is-pass' : 'is-fail'">
        <template v-if="testResult.success">
          对端接收成功<span v-if="testResult.statusCode">（HTTP {{ testResult.statusCode }}）</span>
        </template>
        <template v-else> 对端接收失败：{{ testResult.message || '网络异常或对端未响应' }} </template>
        <span v-if="testResult.costMs != null" class="test-cost">耗时 {{ testResult.costMs }} ms</span>
      </div>
    </el-form>
  <template #footer>
          <el-button @click="close">关闭</el-button>
          <el-button type="primary" :loading="testLoading" @click="submitTest">发送测试</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
.test-result {
  padding: var(--xf-gap-xs)         var(--xf-gap);
  border-radius: var(--xf-radius-sm);
  font-size: var(--xf-font-sm);

  &.is-pass {
    color: var(--xf-success);
    background: var(--xf-success-tint);
  }

  &.is-fail {
    color: var(--xf-danger);
    background: var(--xf-danger-tint);
  }
}

.test-cost {
  margin-left: var(--xf-gap);
  color: var(--xf-text-3);
}
</style>
