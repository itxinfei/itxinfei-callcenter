<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import {
  WEBHOOK_CALLBACK_URL_HINT,
  WEBHOOK_EVENT_OPTIONS,
  saveWebhook,
  updateWebhook,
  type WebhookRecord
} from '@/apis/webhook'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'

const props = defineProps<{
  open: boolean
  /** null 表示新增；传记录表示编辑该订阅 */
  record?: WebhookRecord | null
}>()
const emit = defineEmits<{
  'update:open': [value: boolean]
  saved: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const EVENT_OPTIONS = WEBHOOK_EVENT_OPTIONS
const ENABLED_OPTIONS = [
  { label: '启用中', value: 1 },
  { label: '已停用', value: 0 }
]

const formLoading = ref(false)
const form = reactive({
  name: '',
  url: '',
  secret: '',
  events: [] as string[],
  enabled: 1,
  remark: ''
})

const editingId = computed<Id | undefined>(() => props.record?.id ?? undefined)

function eventCodes(record: WebhookRecord): string[] {
  return (record.events ?? '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
}

/** 每次打开都按当前记录重置，新增即空白表单 */
watch(
  () => props.open,
  (value) => {
    if (!value) return
    const record = props.record ?? null
    form.name = record?.name ?? ''
    form.url = record?.url ?? ''
    // 密钥不回显：留空表示不改原密钥（后端按空处理）
    form.secret = ''
    form.events = record ? eventCodes(record) : []
    form.enabled = record ? (Number(record.enabled) === 0 ? 0 : 1) : 1
    form.remark = record?.remark ?? ''
  },
  { immediate: true }
)

function validateForm() {
  if (!form.name.trim()) return '请填写订阅名称'
  if (!/^https?:\/\/.+/i.test(form.url.trim())) return '推送地址必须以 http:// 或 https:// 开头'
  if (form.secret.trim().length > 128) return '签名密钥过长'
  return ''
}

async function submit() {
  const error = validateForm()
  if (error) {
    message.warning(error)
    return
  }
  formLoading.value = true
  try {
    const payload = {
      name: form.name.trim(),
      url: form.url.trim(),
      secret: form.secret.trim() || undefined,
      // 全部选项都勾上时等价于不限事件，直接提交空数组更贴后端语义
      events: form.events,
      enabled: Number(form.enabled),
      remark: form.remark.trim() || undefined
    }
    if (editingId.value === undefined) {
      await saveWebhook(payload)
      message.success('订阅已保存，事件会推送到该地址')
    } else {
      await updateWebhook({ ...payload, id: editingId.value })
      message.success('订阅已更新')
    }
    visible.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}
</script>

<template>
  <a-modal
    v-model:open="visible"
    :title="editingId === undefined ? '新增事件订阅' : '编辑事件订阅'"
    :confirm-loading="formLoading"
    width="640"
    ok-text="保存"
    cancel-text="取消"
    destroy-on-close
    @ok="submit"
  >
    <a-form layout="vertical">
      <a-form-item label="订阅名称" required>
        <a-input v-model:value="form.name" allow-clear :maxlength="64" placeholder="如：CRM 通话同步" />
      </a-form-item>
      <a-form-item label="推送地址" required>
        <a-input v-model:value="form.url" allow-clear :maxlength="255" :placeholder="WEBHOOK_CALLBACK_URL_HINT" />
        <div class="form-hint">必须以 http:// 或 https:// 开头；请求头 X-ITXINFEI-Delivery 带本次投递标识</div>
      </a-form-item>
      <a-form-item :label="editingId === undefined ? '签名密钥' : '签名密钥（留空不改）'">
        <a-input-password v-model:value="form.secret" allow-clear :maxlength="128" placeholder="留空则不签名" />
        <div class="form-hint">有值时按 HMAC-SHA256 对报文签名，放在请求头 X-ITXINFEI-Signature</div>
      </a-form-item>
      <a-form-item label="订阅事件">
        <a-select v-model:value="form.events" mode="multiple" allow-clear placeholder="不选表示订阅全部事件" :options="EVENT_OPTIONS" />
      </a-form-item>
      <a-form-item label="是否启用">
        <a-switch v-model:checked="form.enabled" :checked-value="1" :un-checked-value="0" checked-children="启用" un-checked-children="停用" />
      </a-form-item>
      <a-form-item label="备注">
        <a-textarea v-model:value="form.remark" :rows="2" :maxlength="200" placeholder="这个订阅是给谁用的" />
      </a-form-item>
    </a-form>
  </a-modal>
</template>

<style scoped lang="less">
.form-hint {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}
</style>
