<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import dayjs, { type Dayjs } from 'dayjs'
import {
  BUSINESS_TYPE_LABELS,
  BUSINESS_TYPE_OPTIONS,
  pageOperateLogs,
  type OperateLog
} from '@/apis/log'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「IP/服务」，其余列定宽避免按内容撑开 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出日志列表 */
const filtersOpen = ref(false)
const loading = ref(false)
const loadError = ref(false)
const list = ref<OperateLog[]>([])
const total = ref(0)
const query = reactive({
  title: '',
  businessType: undefined as string | undefined,
  operName: '',
  pageNum: 1,
  pageSize: 20
})
const dateRange = ref<[Dayjs, Dayjs] | undefined>()

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '操作时间', key: 'createTime', width: 130 },
        { title: '操作人', dataIndex: 'operName', width: 90 },
        { title: '操作标题', dataIndex: 'title', width: 150, ellipsis: true },
        { title: '业务类型', key: 'businessType', width: 90 },
        { title: '状态', key: 'status', width: 70 },
        { title: '操作', key: 'action', width: 76 }
      ]
    : [
        { title: '操作时间', key: 'createTime' },
        { title: '操作人', dataIndex: 'operName' },
        { title: '操作标题', dataIndex: 'title', ellipsis: true },
        { title: '业务类型', key: 'businessType' },
        { title: '状态', key: 'status' },
        { title: 'IP', dataIndex: 'operIp' },
        { title: '服务', dataIndex: 'serverName', ellipsis: true },
        { title: '操作', key: 'action', width: 80 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

function businessTypeLabel(value?: string) {
  if (!value) return '—'
  return BUSINESS_TYPE_LABELS[value] ?? value
}

function statusLabel(value?: number) {
  return Number(value) === 1 ? '异常' : '正常'
}

function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : value
}

function buildParams() {
  return {
    ...query,
    title: query.title.trim() || undefined,
    operName: query.operName.trim() || undefined,
    businessType_eq: query.businessType,
    createTime_dategt: dateRange.value?.[0]?.format('YYYY-MM-DD HH:mm:ss'),
    createTime_datelt: dateRange.value?.[1]?.format('YYYY-MM-DD HH:mm:ss')
  }
}

const hasLogFilter = computed(
  () => Boolean(query.title.trim() || query.operName.trim() || query.businessType || dateRange.value)
)

const logEmptyText = computed(() => {
  if (loadError.value) return '日志加载失败，请稍后重试'
  if (hasLogFilter.value) return '当前筛选条件下没有匹配的操作日志'
  return '还没有操作日志，做一次增删改就会留下记录'
})

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageOperateLogs(buildParams())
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
  query.title = ''
  query.businessType = undefined
  query.operName = ''
  dateRange.value = undefined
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

const detailVisible = ref(false)
const current = ref<OperateLog | null>(null)

function openDetail(record: OperateLog) {
  current.value = record
  detailVisible.value = true
}

/** 参数/返回常是 JSON 字符串，能解析就缩进，解析失败原样展示 */
function pretty(value?: string) {
  if (!value) return '—'
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch {
    return value
  }
}

onMounted(fetchList)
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
            <span class="xf-field__label">操作标题</span>
            <a-input class="xf-w-120" v-model:value="query.title" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">操作人</span>
            <a-input class="xf-w-100" v-model:value="query.operName" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">业务类型</span>
            <a-select class="xf-w-110"
              v-model:value="query.businessType"
              allow-clear
              placeholder="全部"
              :options="BUSINESS_TYPE_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">时间</span>
            <a-range-picker class="xf-w-range"
              v-model:value="dateRange"
              :show-time="!isMobile"
              format="YYYY-MM-DD HH:mm"
              :placeholder="['开始时间', '结束时间']"
            />
          </div>
        </template>
        <a-button type="primary" @click="search">
          <SearchOutlined />
          查询
        </a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
      </div>

      <a-alert
        type="info"
        show-icon
        message="操作日志由底座自动记录增删改、导出等动作；关注异常状态与 IP，排查“谁在什么时候改了什么”。"
        class="xf-mb-md"
      />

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
          <template v-if="column.key === 'createTime'">{{ formatTime(record.createTime) }}</template>
          <template v-else-if="column.key === 'businessType'">
            <a-tag>{{ businessTypeLabel(record.businessType) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="Number(record.status) === 1 ? 'red' : 'green'">{{ statusLabel(record.status) }}</a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'operName'">{{ record.operName || '—' }}</template>
          <template v-else-if="column.key === 'action'">
            <a @click="openDetail(record)">详情</a>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="logEmptyText">
            <template #action>
              <a v-if="loadError" @click="fetchList">重新加载</a>
              <a v-else-if="hasLogFilter" @click="resetQuery">清空筛选</a>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="logEmptyText">
          <template #item="{ item }">
            <div class="log-card">
              <div class="log-card__head">
                <div class="log-card__title">{{ item.title || '未命名操作' }}</div>
                <a-tag :color="Number(item.status) === 1 ? 'red' : 'green'">{{ statusLabel(item.status) }}</a-tag>
              </div>
              <div class="log-card__meta">{{ item.operName || '未知用户' }} · {{ businessTypeLabel(item.businessType) }}</div>
              <div class="log-card__meta">{{ formatTime(item.createTime) }}</div>
              <div class="log-card__meta">IP {{ item.operIp || '—' }} · {{ item.serverName || '—' }}</div>
              <div class="log-card__actions">
                <a-button size="small" @click="openDetail(item)">详情</a-button>
              </div>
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

    <a-drawer v-model:open="detailVisible" title="操作日志详情" :width="isMobile ? '100%' : 640" destroy-on-close>
      <div v-if="current" class="log-detail">
        <div class="log-detail__row"><span>操作时间</span><b>{{ formatTime(current.createTime) }}</b></div>
        <div class="log-detail__row"><span>操作人</span><b>{{ current.operName || '—' }}</b></div>
        <div class="log-detail__row"><span>操作标题</span><b>{{ current.title || '—' }}</b></div>
        <div class="log-detail__row"><span>业务类型</span><b>{{ businessTypeLabel(current.businessType) }}</b></div>
        <div class="log-detail__row"><span>状态</span><b>{{ statusLabel(current.status) }}</b></div>
        <div class="log-detail__row"><span>IP / 服务</span><b>{{ current.operIp || '—' }} · {{ current.serverName || '—' }}</b></div>
        <div class="log-detail__row"><span>请求</span><b>{{ current.method || '—' }} {{ current.url || '' }}</b></div>
        <div class="log-detail__row"><span>方法</span><b>{{ current.methodClass || '—' }}.{{ current.methodName || '—' }}</b></div>
        <div v-if="current.recordId" class="log-detail__row"><span>记录ID</span><b>{{ current.recordId }}</b></div>
        <div v-if="current.errorMsg" class="log-detail__block">
          <div class="log-detail__label">错误消息</div>
          <pre class="log-detail__pre log-detail__pre--error">{{ current.errorMsg }}</pre>
        </div>
        <div class="log-detail__block">
          <div class="log-detail__label">请求参数</div>
          <pre class="log-detail__pre">{{ pretty(current.param) }}</pre>
        </div>
        <div class="log-detail__block">
          <div class="log-detail__label">返回内容</div>
          <pre class="log-detail__pre">{{ pretty(current.returnContent || current.content) }}</pre>
        </div>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap-md);
}

.log-card {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
}

.log-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
}

.log-card__title {
  font-weight: 600;
}

.log-card__meta {
  color: var(--xf-text-2);
}

.log-card__actions {
  margin-top: var(--xf-gap-xs);
}

.log-detail {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  max-height: 68vh;
  overflow-y: auto;
}

.log-detail__row {
  display: flex;
  gap: var(--xf-gap);
  font-size: var(--xf-font-sm);
}

.log-detail__row span {
  flex: 0 0 84px;
  color: var(--xf-text-2);
}

.log-detail__row b {
  word-break: break-all;
  font-weight: 500;
}

.log-detail__block {
  border-top: 1px solid var(--xf-border);
  padding-top: var(--xf-gap);
}

.log-detail__label {
  margin-bottom: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.log-detail__pre {
  margin: 0;
  padding: var(--xf-gap) var(--xf-gap);
  max-height: 220px;
  overflow: auto;
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
  font-size: var(--xf-font-xs);
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}

.log-detail__pre--error {
  background: var(--xf-danger-tint);
  color: var(--xf-danger);
}
</style>
