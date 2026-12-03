<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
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
  <a-modal
    v-model:open="visible"
    title="试推测试报文"
    :confirm-loading="testLoading"
    width="520"
    ok-text="发送测试"
    cancel-text="关闭"
    @ok="submitTest"
    @cancel="close"
  >
    <a-form layout="vertical">
      <a-form-item label="目标地址" required>
        <a-input v-model:value="testForm.url" allow-clear :maxlength="255" :placeholder="WEBHOOK_CALLBACK_URL_HINT" />
      </a-form-item>
      <a-form-item label="签名密钥">
        <a-input-password v-model:value="testForm.secret" allow-clear :maxlength="128" placeholder="留空则不签名" />
      </a-form-item>
      <a-form-item label="事件类型">
        <a-select v-model:value="testForm.event" :options="EVENT_OPTIONS" />
      </a-form-item>
      <div v-if="testResult" class="test-result" :class="testResult.success ? 'is-pass' : 'is-fail'">
        <template v-if="testResult.success">
          对端接收成功<span v-if="testResult.statusCode">（HTTP {{ testResult.statusCode }}）</span>
        </template>
        <template v-else> 对端接收失败：{{ testResult.message || '网络异常或对端未响应' }} </template>
        <span v-if="testResult.costMs != null" class="test-cost">耗时 {{ testResult.costMs }} ms</span>
      </div>
    </a-form>
  </a-modal>
</template>

<style scoped lang="less">
.test-result {
  padding: var(--xf-gap-xs) var(--xf-gap);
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
