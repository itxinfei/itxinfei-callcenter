<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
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
import { xfTagType } from '@/consts/status'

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

function onLogTableChange(current = 1, pageSize = 20){
  logQuery.pageNum = current ?? 1
  logQuery.pageSize = pageSize ?? 10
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
  <el-drawer v-model="visible" title="投递记录" :size="isMobile ? '100%' : 720" destroy-on-close @close="close">
    <div class="log-toolbar">
      <div class="xf-field">
        <span class="xf-field__label">订阅</span>
        <el-select class="xf-w-160" v-model="logQuery.webhookId" clearable placeholder="全部订阅">
          <el-option v-for="item in webhookOptions" :key="item.id" :value="item.id">{{ item.name }}</el-option>
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">事件</span>
        <el-select class="xf-w-120" v-model="logQuery.eventType" clearable placeholder="全部"  >
<el-option v-for="(opt, optIdx) in LOG_EVENT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">结果</span>
        <el-select class="xf-w-90" v-model="logQuery.success" clearable placeholder="全部"  >
<el-option v-for="(opt, optIdx) in LOG_SUCCESS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
      </div>
      <el-button type="primary" size="small" @click="searchLogs">查询</el-button>
      <el-button size="small" @click="resetLogs">重置</el-button>
    </div>

    <el-alert
 v-if="logError"
 class="log-error"
 type="error"
 show-icon
 title="投递记录取不到，稍后重试"
    />

    <el-table v-if="!isMobile" :data="logs" v-loading="logLoading" row-key="id" size="small">
<el-table-column label="事件类型" width="110">
        <template #default="{ row }">
        <el-tag>{{ webhookEventLabel(row.eventType) || row.eventType || '—' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column label="结果" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.success ? 'success' : 'error')">{{ row.success ? '成功' : '失败' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column prop="statusCode" label="HTTP" width="72" align="right">
        <template #default="{ row }">
        {{ row.statusCode ?? '—' }}
        </template>
        </el-table-column>
        <el-table-column label="耗时(ms)" width="80" align="right">
        <template #default="{ row }">
        {{ row.costMs ?? '—' }}
        </template>
        </el-table-column>
        <el-table-column prop="deliveryId" label="投递标识" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column label="响应 / 错误" width="150" show-overflow-tooltip>
        <template #default="{ row }">
        <span class="resp-text" :title="row.responseText">{{ row.responseText || '—' }}</span>
        </template>
        </el-table-column>
        <el-table-column label="操作" width="110">
        <template #default="{ row }">
        <el-space>
        <a v-if="!row.success" @click="retryLog(row)">重发</a>
        <a @click="showPayload(row)">报文</a>
        </el-space>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="还没有投递记录，触发一次呼叫事件或点「测试」试试" />
        </template>
      </el-table>
    <el-pagination
      :current-page="logQuery.pageNum"
      :page-size="logQuery.pageSize"
      :total="logTotal"
      :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
      @change="onLogTableChange"
    />

    <template v-if="isMobile">
      <MobileCardList :items="logs" :loading="logLoading" empty-description="还没有投递记录">
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div class="xf-mcard__title">
              <el-tag :type="xfTagType(item.success ? 'success' : 'error')">{{ item.success ? '成功' : '失败' }}</el-tag>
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
            <el-button v-if="!item.success" size="small" @click="retryLog(item)">重发</el-button>
            <el-button size="small" @click="showPayload(item)">报文</el-button>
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
    <el-dialog v-model="payloadVisible" title="推送报文" :width="isMobile ? '100%' : 640" >
      <pre class="payload-view">{{ payloadText }}</pre>
    </el-dialog>
  </el-drawer>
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
