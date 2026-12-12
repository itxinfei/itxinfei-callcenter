<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import {
  PlusOutlined,
  ReloadOutlined,
  SendOutlined
} from '@ant-design/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  pageWebhook,
  removeWebhook,
  webhookEventLabel,
  type WebhookRecord
} from '@/apis/webhook'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import WebhookFormModal from './components/WebhookFormModal.vue'
import WebhookTestModal from './components/WebhookTestModal.vue'
import WebhookLogDrawer from './components/WebhookLogDrawer.vue'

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
  { title: '操作', key: 'action', width: 170 }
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

// ── 子弹层：表单 / 测试 / 投递记录 ──
const formOpen = ref(false)
const editing = ref<WebhookRecord | null>(null)
const testOpen = ref(false)
const testTarget = ref<WebhookRecord | null>(null)
const logOpen = ref(false)
const logWebhookId = ref<Id | null>(null)

function openCreate() {
  editing.value = null
  formOpen.value = true
}

function openEdit(record: WebhookRecord) {
  editing.value = record
  formOpen.value = true
}

function openTest(record?: WebhookRecord) {
  testTarget.value = record ?? null
  testOpen.value = true
}

function openLogs(record?: WebhookRecord) {
  logWebhookId.value = record?.id ?? null
  logOpen.value = true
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
            <div class="action-cell">
              <a @click="openTest(record)">测试</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="edit" @click="openEdit(record)">编辑</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
              <a class="danger-link" @click="confirmRemove(record)">删除</a>
            </div>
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

    <WebhookFormModal v-model:open="formOpen" :record="editing" @saved="fetchList" />
    <WebhookTestModal v-model:open="testOpen" :target="testTarget" />
    <WebhookLogDrawer
      v-model:open="logOpen"
      :webhook-id="logWebhookId"
      :webhook-options="list.map((item) => ({ id: item.id, name: item.name }))"
    />
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger);
}

.url-link {
  color: var(--xf-primary);

  &:hover {
    text-decoration: underline;
  }
}

.url-text {
  word-break: break-all;
  text-align: right;
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
