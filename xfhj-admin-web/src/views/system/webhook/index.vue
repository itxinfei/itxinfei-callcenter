<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import {
  DeleteOutlined,
  EditOutlined,
  PlusOutlined,
  ReloadOutlined,
  SendOutlined
} from '@ant-design/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  WEBHOOK_EVENT_OPTIONS,
  pageWebhook,
  pageWebhookLog,
  removeWebhook,
  retryWebhookLog,
  saveWebhook,
  testWebhook,
  updateWebhook,
  webhookEventLabel,
  type WebhookLog,
  type WebhookRecord,
  type WebhookTestResult
} from '@/apis/webhook'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作「还没有订阅」 */
const loadError = ref(false)
const list = ref<WebhookRecord[]>([])
const total = ref(0)
const query = reactive({
  name: '',
  url: '',
  enabled: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

const EVENT_OPTIONS = WEBHOOK_EVENT_OPTIONS
const ENABLED_OPTIONS = [
  { label: '启用中', value: 1 },
  { label: '已停用', value: 0 }
]

/* 列宽预算：1024 视口侧栏展开时内容区约 688px，五列总和 656 <= 它 */
const columns = [
  { title: '订阅名称', dataIndex: 'name', width: 150, ellipsis: true },
  { title: '推送地址', dataIndex: 'url', width: 170, ellipsis: true },
  { title: '订阅事件', key: 'events', width: 110 },
  { title: '状态', key: 'enabled', width: 76 },
  { title: '操作', key: 'action', width: 150 }
]

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasFilter = computed(
  () => Boolean(query.name.trim()) || Boolean(query.url.trim()) || query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '事件订阅暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有订阅，换个条件再试'
      : '还没有事件订阅，加一条把呼叫事件推给业务系统'
)

function eventCodes(record: WebhookRecord): string[] {
  return (record.events ?? '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
}

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageWebhook({
      ...query,
      name: query.name.trim() || undefined,
      url: query.url.trim() || undefined
    })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.url = ''
  query.enabled = undefined
  query.pageNum = 1
  fetchList()
}

function onTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

// ── 新增 / 编辑 ──
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | undefined>(undefined)
const form = reactive({
  name: '',
  url: '',
  secret: '',
  events: [] as string[],
  enabled: 1,
  remark: ''
})

function openCreate() {
  editingId.value = undefined
  form.name = ''
  form.url = ''
  form.secret = ''
  form.events = []
  form.enabled = 1
  form.remark = ''
  formVisible.value = true
}

function openEdit(record: WebhookRecord) {
  editingId.value = record.id
  form.name = record.name
  form.url = record.url
  // 密钥不回显：留空表示不改原密钥（后端按空处理）
  form.secret = ''
  form.events = eventCodes(record)
  form.enabled = Number(record.enabled) === 0 ? 0 : 1
  form.remark = record.remark ?? ''
  formVisible.value = true
}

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
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: WebhookRecord) {
  confirmAction({
    title: '删除事件订阅',
    content: `确认删除「${record.name}」？之后呼叫事件不再推送到该地址。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeWebhook(record.id as Id)
        message.success('订阅已删除')
        if (list.value.length === 1 && query.pageNum > 1) {
          query.pageNum -= 1
        }
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

// ── 配置自检：向地址推一条测试报文 ──
const testVisible = ref(false)
const testLoading = ref(false)
const testForm = reactive({
  url: '',
  secret: '',
  event: 'test'
})
const testResult = ref<WebhookTestResult | null>(null)

function openTest(record?: WebhookRecord) {
  testForm.url = record?.url ?? form.url.trim()
  testForm.secret = record?.secret ?? ''
  testForm.event = 'test'
  testResult.value = null
  testVisible.value = true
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
    testResult.value = result
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    testLoading.value = false
  }
}

// ── 投递记录抽屉 ──
const logVisible = ref(false)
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
  { title: 'HTTP', dataIndex: 'statusCode', width: 72 },
  { title: '耗时(ms)', key: 'costMs', width: 80 },
  { title: '投递标识', dataIndex: 'deliveryId', width: 130, ellipsis: true },
  { title: '响应 / 错误', key: 'responseText', width: 150, ellipsis: true },
  { title: '操作', key: 'action', width: 110 }
]

const LOG_EVENT_OPTIONS = [{ label: '全部事件', value: '' }, ...WEBHOOK_EVENT_OPTIONS]
const LOG_SUCCESS_OPTIONS = [
  { label: '成功', value: true },
  { label: '失败', value: false }
]

function openLogs(record?: WebhookRecord) {
  logQuery.webhookId = record?.id
  logQuery.eventType = undefined
  logQuery.success = undefined
  logQuery.pageNum = 1
  logVisible.value = true
  fetchLogs()
}

async function fetchLogs() {
  logLoading.value = true
  logError.value = false
  try {
    const res = await pageWebhookLog({
      ...logQuery,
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
  logQuery.webhookId = undefined
  logQuery.eventType = undefined
  logQuery.success = undefined
  logQuery.pageNum = 1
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

onMounted(() => {
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">名称</span>
            <a-input class="xf-w-130" v-model:value="query.name" allow-clear placeholder="模糊搜索" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">地址</span>
            <a-input class="xf-w-150" v-model:value="query.url" allow-clear placeholder="模糊搜索" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">状态</span>
            <a-select
              class="xf-w-100"
              v-model:value="query.enabled"
              allow-clear
              placeholder="全部"
              :options="ENABLED_OPTIONS"
            />
          </div>
        </template>
        <a-button type="primary" @click="search">
          <ReloadOutlined />
          查询
        </a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">重置</a-button>
        <div class="toolbar__right">
          <a-button @click="openLogs()">
            <SendOutlined />
            投递记录
          </a-button>
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新增' : '新增订阅' }}
          </a-button>
        </div>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'events'">
            <a-tag v-if="!eventCodes(record).length" color="blue">全部事件</a-tag>
            <a-space v-else :size="4" wrap>
              <a-tag v-for="code in eventCodes(record).slice(0, 2)" :key="code">
                {{ webhookEventLabel(code) }}
              </a-tag>
              <a-tag v-if="eventCodes(record).length > 2">
                +{{ eventCodes(record).length - 2 }}
              </a-tag>
            </a-space>
          </template>
          <template v-else-if="column.key === 'enabled'">
            <a-tag :color="Number(record.enabled) === 1 ? 'success' : 'default'">
              {{ Number(record.enabled) === 1 ? '启用' : '停用' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openTest(record)">测试</a>
              <a @click="openEdit(record)">
                <EditOutlined />
                编辑
              </a>
              <a class="danger-link" @click="confirmRemove(record)">
                <DeleteOutlined />
                删除
              </a>
            </a-space>
          </template>
          <template v-else-if="column.dataIndex === 'url'">
            <a :href="record.url" target="_blank" rel="noopener noreferrer" class="url-link">{{ record.url }}</a>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新增订阅</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title" :title="item.name">{{ item.name }}</div>
              <div class="xf-mcard__sub">
                <a-tag :color="Number(item.enabled) === 1 ? 'success' : 'default'" class="xf-mtag">
                  {{ Number(item.enabled) === 1 ? '启用' : '停用' }}
                </a-tag>
              </div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>地址</span>
                <b class="url-text">{{ item.url }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>事件</span>
                <b>{{ eventCodes(item).length ? eventCodes(item).map(webhookEventLabel).join('、') : '全部事件' }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>备注</span>
                <b>{{ item.remark || '—' }}</b>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" @click="openTest(item)">测试</a-button>
              <a-button size="small" @click="openEdit(item)">
                <EditOutlined />
                编辑
              </a-button>
              <a-button size="small" danger @click="confirmRemove(item)">
                <DeleteOutlined />
                删除
              </a-button>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="handleMobilePage"
        />
      </template>
    </div>

    <!-- 新增 / 编辑订阅 -->
    <a-modal
      v-model:open="formVisible"
      :title="editingId === undefined ? '新增事件订阅' : '编辑事件订阅'"
      :confirm-loading="formLoading"
      width="560"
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
          <a-input v-model:value="form.url" allow-clear :maxlength="255" placeholder="https://crm.example.com/xfhj/callback" />
          <div class="form-hint">必须以 http:// 或 https:// 开头；请求头 X-XFHJ-Delivery 带本次投递标识</div>
        </a-form-item>
        <a-form-item :label="editingId === undefined ? '签名密钥' : '签名密钥（留空不改）'">
          <a-input-password v-model:value="form.secret" allow-clear :maxlength="128" placeholder="留空则不签名" />
          <div class="form-hint">有值时按 HMAC-SHA256 对报文签名，放在请求头 X-XFHJ-Signature</div>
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

    <!-- 配置自检 -->
    <a-modal
      v-model:open="testVisible"
      title="试推测试报文"
      :confirm-loading="testLoading"
      width="520"
      ok-text="发送测试"
      cancel-text="关闭"
      @ok="submitTest"
    >
      <a-form layout="vertical">
        <a-form-item label="目标地址" required>
          <a-input v-model:value="testForm.url" allow-clear :maxlength="255" placeholder="https://crm.example.com/xfhj/callback" />
        </a-form-item>
        <a-form-item label="签名密钥">
          <a-input-password v-model:value="testForm.secret" allow-clear :maxlength="128" placeholder="留空则不签名" />
        </a-form-item>
        <a-form-item label="事件类型">
          <a-select v-model:value="testForm.event" :options="[{ label: '测试事件（test）', value: 'test' }, ...WEBHOOK_EVENT_OPTIONS]" />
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

    <!-- 投递记录 -->
    <a-drawer v-model:open="logVisible" title="投递记录" width="860" destroy-on-close>
      <div class="log-toolbar">
        <div class="xf-field">
          <span class="xf-field__label">订阅</span>
          <a-select class="xf-w-160" v-model:value="logQuery.webhookId" allow-clear placeholder="全部订阅">
            <a-select-option v-for="item in list" :key="item.id" :value="item.id">{{ item.name }}</a-select-option>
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
        type="error"
        show-icon
        message="投递记录取不到，稍后重试"
        style="margin-bottom: var(--xf-gap)"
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
    </a-drawer>

    <!-- 报文查看 -->
    <a-modal v-model:open="payloadVisible" title="推送报文" width="640" :footer="null">
      <pre class="payload-view">{{ payloadText }}</pre>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger, #dc2626);
}

.url-link {
  color: var(--xf-brand);

  &:hover {
    text-decoration: underline;
  }
}

.url-text {
  word-break: break-all;
  text-align: right;
}

.form-hint {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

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

.log-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap-sm);
  align-items: center;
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
