<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { CheckOutlined } from '@ant-design/icons-vue'
import {
  NOTIFY_TYPE_COLORS,
  NOTIFY_TYPE_LABELS,
  getNotifyUnreadCount,
  pageNotify,
  readAllNotify,
  readNotify,
  type NotifyItem
} from '@/apis/notify'
import { getUser } from '@/utils/auth'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'

const router = useRouter()
const userId = getUser()?.userId
/** 未读筛选：0 只看未读，空串看全部 */
const readFilter = ref<number | ''>(0)
const loading = ref(false)
/** 接口失败不当作"没有通知" */
const loadError = ref(false)
const list = ref<NotifyItem[]>([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 20 })

const FILTER_OPTIONS = [
  { label: '未读', value: 0 },
  { label: '全部', value: '' }
]

function formatTime(value?: string) {
  if (!value) return '—'
  return String(value).slice(0, 16)
}

const emptyText = computed(() =>
  loadError.value
    ? '通知暂时取不到，稍后重试'
    : readFilter.value === 0
      ? '没有未读通知，派单、认领、催办都会出现在这里'
      : '还没有通知，工单派发后会第一时间告诉你'
)

function clearFilter() {
  readFilter.value = ''
  reload()
}

async function load() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageNotify({
      userId,
      readStatus: readFilter.value === '' ? undefined : Number(readFilter.value),
      pageNum: query.pageNum,
      pageSize: query.pageSize
    })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    message.error(getErrorMessage(e))
    list.value = []
    total.value = 0
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function reload() {
  query.pageNum = 1
  load()
}

function onFilterChange() {
  reload()
}

function onPageChange(page: number, size = query.pageSize) {
  query.pageNum = page
  query.pageSize = size
  load()
}

/**
 * 点一条即标已读并跳转来源单。
 * bizType/bizId 由后端在派单、认领、关闭、催办时写入，这里只负责把处理人带到工单详情。
 */
async function openNotify(item: NotifyItem) {
  if (item.readStatus !== 1 && item.id) {
    try {
      await readNotify(item.id, userId)
      item.readStatus = 1
      item.readTime = new Date().toISOString().slice(0, 19).replace('T', ' ')
    } catch (e) {
      message.error(getErrorMessage(e))
    }
  }
  const bizType = String(item.bizType ?? '').toUpperCase()
  if (bizType === 'TICKET' && item.bizId) {
    router.push({ path: '/calling/ticket', query: { open: String(item.bizId) } })
  }
  emitNotifyRead()
}

/** 广播：通知已读变化，让顶栏红点立即重取 */
function emitNotifyRead() {
  window.dispatchEvent(new CustomEvent('xfhj:notify-read'))
}

async function readAll() {
  try {
    await readAllNotify(userId)
    message.success('已全部标为已读')
    await load()
    emitNotifyRead()
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

onMounted(async () => {
  await load()
  /* 与顶栏红点同源，进页面顺手校正一次 */
  try {
    const res = await getNotifyUnreadCount(userId)
    if (Number(res?.data) > 0 && list.value.every((item) => item.readStatus === 1)) reload()
  } catch {
    // 校正失败不影响列表
  }
})
</script>

<template>
  <div class="xf-page notify-page">
    <div class="toolbar">
      <a-radio-group
        v-model:value="readFilter"
        class="toolbar__filter"
        option-type="button"
        :options="FILTER_OPTIONS"
        @change="onFilterChange"
      />
      <a-button :disabled="!list.some((item) => item.readStatus === 0)" @click="readAll">
        <CheckOutlined />
        全部已读
      </a-button>
    </div>

    <!-- 首屏才转圈；刷新已有数据时静默替换，不整页遮罩 -->
    <a-spin :spinning="loading && !list.length">
      <div v-if="list.length" class="notify-list">
        <button
          v-for="item in list"
          :key="item.id"
          type="button"
          class="notify-row"
          :class="{ 'notify-row--unread': item.readStatus === 0 }"
          :title="item.content || item.title"
          @click="openNotify(item)"
        >
          <span class="notify-head">
            <a-tag :color="NOTIFY_TYPE_COLORS[item.type ?? 0]">
              {{ NOTIFY_TYPE_LABELS[item.type ?? 0] || '通知' }}
            </a-tag>
            <span class="notify-title">{{ item.title }}</span>
            <span v-if="item.readStatus === 0" class="notify-unread">未读</span>
          </span>
          <span v-if="item.content" class="notify-content">{{ item.content }}</span>
          <span class="notify-time">{{ formatTime(item.createTime) }}</span>
        </button>
      </div>
      <EmptyState v-else-if="!loading" :description="emptyText">
        <template #action>
          <a-button v-if="loadError" type="link" @click="load">重新加载</a-button>
          <a-button v-else-if="readFilter === 0" type="link" @click="clearFilter">清空筛选</a-button>
          <a-button v-else type="link" @click="load">刷新</a-button>
        </template>
      </EmptyState>
    </a-spin>

    <a-pagination
      v-if="total > 0"
      class="pager"
      :current="query.pageNum"
      :page-size="query.pageSize"
      :total="total"
      show-size-changer
      :show-total="(value: number) => `共 ${value} 条`"
      @change="onPageChange"
    />
  </div>
</template>

<style scoped lang="less">
.notify-page {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
}

.toolbar {
  justify-content: space-between;
}

.toolbar__filter {
  flex: none;
}

.notify-list {
  display: flex;
  flex-direction: column;
  background: var(--xf-surface);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  overflow: hidden;
}

.notify-row {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  width: 100%;
  padding: var(--xf-gap) var(--xf-gap-md);
  border: none;
  border-bottom: 1px solid var(--xf-border);
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.15s ease;

  &:last-child {
    border-bottom: none;
  }

  &:hover {
    background: var(--xf-bg);
  }
}

.notify-row--unread .notify-title {
  font-weight: 600;
  color: var(--xf-text-1);
}

.notify-head {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.notify-title {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.notify-unread {
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-primary);
}

.notify-content {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
  word-break: break-all;
}

.notify-time {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.pager {
  align-self: flex-end;
}
</style>
