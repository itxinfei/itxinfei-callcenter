<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import {
  WEBHOOK_EVENT_OPTIONS,
  pageWebhookLog,
  retryWebhookLog,
  webhookEventLabel,
  type WebhookLog
} from '@/apis/webhook'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const props = defineProps<{
  open: boolean
  /** 从某条订阅进来时按该订阅过滤；全部记录时传 null */
  webhookId?: Id | null
  /** 订阅下拉选项，来自主列表 */
  webhookOptions: { id: Id; name: string }[]
}>()
const emit = defineEmits<{
  'update:open': [value: boolean]
}>()

const { isMobile } = useViewport()
const visible = ref(false)
const logLoading = ref(false)
const logError = ref(false)
const logs = ref<WebhookLog[]>([])
const logTotal = ref(0)
const logQuery = reactive({
  webhookId: undefined as Id | undefined,
  eventType: undefined as string | undefined,
  success: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 10
})

const logColumns = [
  { title: '事件类型', key: 'eventType', width: 110 },
  { title: '结果', key: 'success', width: 80 },
  { title: 'HTTP', dataIndex: 'statusCode', width: 72, align: 'right' as const },
  { title: '耗时(ms)', key: 'costMs', width: 80, align: 'right' as const },
  { title: '投递标识', dataIndex: 'deliveryId', width: 130, ellipsis: true },
  { title: '响应 / 错误', key: 'responseText', width: 150, ellipsis: true },
  { title: '操作', key: 'action', width: 110 }
]

const LOG_EVENT_OPTIONS = [{ label: '全部事件', value: '' }, ...WEBHOOK_EVENT_OPTIONS]
const LOG_SUCCESS_OPTIONS = [
  { label: '成功', value: true },
  { label: '失败', value: false }
]

function resetQuery() {
  logQuery.eventType = undefined
  logQuery.success = undefined
  logQuery.pageNum = 1
}

async function fetchLogs() {
  logLoading.value = true
  logError.value = false
  try {
    const res = await pageWebhookLog({
      ...logQuery,
      webhookId: logQuery.webhookId ?? undefined,
      eventType: logQuery.eventType || undefined
    })
    logs.value = res.data?.list ?? []
    logTotal.value = res.data?.total ?? 0
  } catch (e) {
    logs.value = []
    logTotal.value = 0
    logError.value = true
    message.error(getErrorMessage(e))
  } finally {
    logLoading.value = false
  }
}

function searchLogs() {
  logQuery.pageNum = 1
  fetchLogs()
}

function resetLogs() {
  resetQuery()
  fetchLogs()
}

function onLogTableChange(page: { current?: number; pageSize?: number }) {
  logQuery.pageNum = page.current ?? 1
  logQuery.pageSize = page.pageSize ?? 10
  fetchLogs()
}

function handleLogMobilePage(page: number) {
  logQuery.pageNum = page
  fetchLogs()
}

async function retryLog(log: WebhookLog) {
  try {
    await retryWebhookLog(log.id as Id)
    message.success('已按原报文重新投递')
    fetchLogs()
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

// ── 报文查看 ──
const payloadVisible = ref(false)
const payloadText = ref('')

function showPayload(log: WebhookLog) {
  const raw = log.payload ?? ''
  try {
    payloadText.value = JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    payloadText.value = raw || '（无报文）'
  }
  payloadVisible.value = true
}

function close() {
  visible.value = false
  emit('update:open', false)
}

watch(
  () => props.open,
  (value) => {
    visible.value = value
    if (!value) return
    logQuery.webhookId = props.webhookId ?? undefined
    resetQuery()
    fetchLogs()
  },
  { immediate: true }
)

</script>

<template>
  <a-drawer v-model:open="visible" title="投递记录" :width="isMobile ? '100%' : 720" destroy-on-close @cancel="close">
    <div class="log-toolbar">
      <div class="xf-field">
        <span class="xf-field__label">订阅</span>
        <a-select class="xf-w-160" v-model:value="logQuery.webhookId" allow-clear placeholder="全部订阅">
          <a-select-option v-for="item in webhookOptions" :key="item.id" :value="item.id">{{ item.name }}</a-select-option>
        </a-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">事件</span>
        <a-select class="xf-w-120" v-model:value="logQuery.eventType" allow-clear placeholder="全部" :options="LOG_EVENT_OPTIONS" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">结果</span>
        <a-select class="xf-w-90" v-model:value="logQuery.success" allow-clear placeholder="全部" :options="LOG_SUCCESS_OPTIONS" />
      </div>
      <a-button type="primary" size="small" @click="searchLogs">查询</a-button>
      <a-button size="small" @click="resetLogs">重置</a-button>
    </div>

    <a-alert
      v-if="logError"
      class="log-error"
      type="error"
      show-icon
      message="投递记录取不到，稍后重试"
    />

    <a-table
      v-if="!isMobile"
      :columns="logColumns"
      :data-source="logs"
      :loading="logLoading"
      :pagination="{
        current: logQuery.pageNum,
        pageSize: logQuery.pageSize,
        total: logTotal,
        showSizeChanger: true,
        showTotal: (v: number) => `共 ${v} 条`
      }"
      row-key="id"
      size="small"
      @change="onLogTableChange"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'eventType'">
          <a-tag>{{ webhookEventLabel(record.eventType) || record.eventType || '—' }}</a-tag>
        </template>
        <template v-else-if="column.key === 'success'">
          <a-tag :color="record.success ? 'success' : 'error'">{{ record.success ? '成功' : '失败' }}</a-tag>
        </template>
        <template v-else-if="column.key === 'costMs'">{{ record.costMs ?? '—' }}</template>
        <template v-else-if="column.key === 'responseText'">
          <span class="resp-text" :title="record.responseText">{{ record.responseText || '—' }}</span>
        </template>
        <template v-else-if="column.key === 'action'">
          <a-space>
            <a v-if="!record.success" @click="retryLog(record)">重发</a>
            <a @click="showPayload(record)">报文</a>
          </a-space>
        </template>
        <template v-else-if="column.dataIndex === 'statusCode'">{{ record.statusCode ?? '—' }}</template>
      </template>
      <template #emptyText>
        <EmptyState description="还没有投递记录，触发一次呼叫事件或点「测试」试试" />
      </template>
    </a-table>

    <template v-else>
      <MobileCardList :items="logs" :loading="logLoading" empty-description="还没有投递记录">
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div class="xf-mcard__title">
              <a-tag :color="item.success ? 'success' : 'error'">{{ item.success ? '成功' : '失败' }}</a-tag>
              {{ webhookEventLabel(item.eventType) || item.eventType || '—' }}
            </div>
            <div class="xf-mcard__sub">
              HTTP {{ item.statusCode ?? '—' }} · {{ item.costMs ?? '—' }} ms
            </div>
          </div>
          <div class="xf-mcard__rows">
            <div class="xf-mcard__row"><span>投递标识</span><b>{{ item.deliveryId || '—' }}</b></div>
            <div class="xf-mcard__row"><span>响应</span><b>{{ item.responseText || '—' }}</b></div>
          </div>
          <div class="xf-mcard__actions">
            <a-button v-if="!item.success" size="small" @click="retryLog(item)">重发</a-button>
            <a-button size="small" @click="showPayload(item)">报文</a-button>
          </div>
        </template>
      </MobileCardList>
      <MobilePager
        :page-num="logQuery.pageNum"
        :page-size="logQuery.pageSize"
        :total="logTotal"
        @change="handleLogMobilePage"
      />
    </template>

    <!-- 报文查看 -->
    <a-modal v-model:open="payloadVisible" title="推送报文" :width="isMobile ? '100%' : 640" :footer="null">
      <pre class="payload-view">{{ payloadText }}</pre>
    </a-modal>
  </a-drawer>
</template>

<style scoped lang="less">
.log-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap);
  align-items: center;
  margin-bottom: var(--xf-gap);
}

.log-error {
  margin-bottom: var(--xf-gap);
}

.resp-text {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  vertical-align: bottom;
}

.payload-view {
  max-height: 60vh;
  margin: 0;
  padding: var(--xf-gap);
  overflow: auto;
  font-family: Consolas, Monaco, monospace;
  font-size: var(--xf-font-xs);
  line-height: 1.6;
  color: var(--xf-text-2);
  background: var(--xf-fill-1);
  border-radius: var(--xf-radius-sm);
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
