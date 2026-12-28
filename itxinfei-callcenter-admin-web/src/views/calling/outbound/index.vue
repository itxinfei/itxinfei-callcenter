<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  listOutboundRoutes,
  listOutboundTrunks,
  getOutboundTask,
  pageOutboundTasks,
  removeOutboundTask,
  startOutboundTask,
  pauseOutboundTask,
  finishOutboundTask,
  type OutboundRouteOption,
  type OutboundTask,
  type OutboundTrunkOption
} from '@/apis/outbound'
import { getErrorMessage } from '@/utils/error'
import { usePagedList } from '@/composables/usePagedList'
import { useViewport } from '@/composables/useViewport'
import OutboundFilterBar from './components/OutboundFilterBar.vue'
import OutboundTaskList from './components/OutboundTaskList.vue'
import OutboundTaskFormDrawer from './components/OutboundTaskFormDrawer.vue'
import OutboundPhoneDrawer from './components/OutboundPhoneDrawer.vue'

const { isMobile } = useViewport()

const routes = ref<OutboundRouteOption[]>([])
const trunks = ref<OutboundTrunkOption[]>([])
const {
  loading,
  loadError,
  list,
  total,
  query,
  reload: fetchList,
  search,
  reset: resetQuery,
  onPageChange: handleTableChange
} = usePagedList({
  initialQuery: {
    name: '',
    startWay: undefined as number | undefined,
    status: undefined as number | undefined,
    pageNum: 1,
    pageSize: 20
  },
  fetcher: async (q) => {
    const res = await pageOutboundTasks({ ...q })
    return { list: res.data?.list ?? [], total: res.data?.total ?? 0 }
  }
})

const lineOptions = computed(() =>
  trunks.value.map((item) => ({
    label: `${item.name}${item.lineNumber ? `（${item.lineNumber}）` : ''}`,
    value: `trunk_${item.id}`
  }))
)

const hasFilter = computed(
  () => Boolean(query.name.trim()) || query.startWay !== undefined || query.status !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '外呼任务暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有外呼任务，换个条件再试'
      : '还没有外呼任务，导入号码就能开始打'
)

async function loadOptions() {
  try {
    const [routeRes, trunkRes] = await Promise.all([listOutboundRoutes(), listOutboundTrunks()])
    routes.value = routeRes.data ?? []
    trunks.value = trunkRes.data ?? []
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formEditingId = ref<string | null>(null)
const formDetail = ref<OutboundTask | null>(null)

function openCreate() {
  formEditingId.value = null
  formDetail.value = null
  formVisible.value = true
}

async function openEdit(record: OutboundTask) {
  if (record.status === 1) {
    message.warning('任务进行中，请先暂停再编辑')
    return
  }
  if (!record.id) return
  try {
    const res = await getOutboundTask(record.id)
    const detail = res.data
    if (!detail) return
    formEditingId.value = detail.id
    formDetail.value = detail
    formVisible.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemove(record: OutboundTask) {
  confirmAction({
    title: '删除外呼任务',
    okText: '删除',
    content: `确认删除「${record.name}」？任务下已导入的号码会一并删除。`,
    okType: 'danger',
    onOk: async () => {
      if (!record.id) return
      try {
        await removeOutboundTask(record.id)
        message.success(`已删除任务 ${record.name}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

async function changeTaskStatus(record: OutboundTask, action: 'start' | 'pause' | 'finish') {
  if (!record.id) return
  const loadingKey = message.info(action === 'start' ? '正在启动…' : action === 'pause' ? '正在暂停…' : '正在结束…')
  try {
    if (action === 'start') await startOutboundTask(record.id)
    if (action === 'pause') await pauseOutboundTask(record.id)
    if (action === 'finish') await finishOutboundTask(record.id)
    loadingKey.close()
    message.success(
      `${action === 'start' ? '已启动' : action === 'pause' ? '已暂停' : '已结束'}任务 ${record.name}`
    )
    fetchList()
  } catch (e) {
    loadingKey.close()
    message.error(getErrorMessage(e))
  }
}

function confirmStart(record: OutboundTask) {
  confirmAction({
    title: '启动外呼任务',
    content: `启动后会对「${record.name}」中未拨打的号码立即发起外呼，坐席线路会真实占用。确认号码与线路配置无误？`,
    okText: '启动',
    onOk: () => changeTaskStatus(record, 'start')
  })
}

function confirmFinish(record: OutboundTask) {
  confirmAction({
    title: '结束任务',
    content: `结束后「${record.name}」未拨打的号码不会继续外呼，需要重新导入号码才能再次启动。确认结束？`,
    okText: '结束',
    onOk: () => changeTaskStatus(record, 'finish')
  })
}

/* ---------------------------- 号码抽屉 ---------------------------- */
const phoneVisible = ref(false)
const phoneTask = ref<OutboundTask | null>(null)

async function openPhones(record: OutboundTask) {
  phoneTask.value = record
  phoneVisible.value = true
}

onMounted(() => {
  loadOptions()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <OutboundFilterBar
        v-model:name="query.name"
        v-model:start-way="query.startWay"
        v-model:status="query.status"
        :is-mobile="isMobile"
        @search="search"
        @reset="resetQuery"
        @create="openCreate"
      />

      <OutboundTaskList
        :list="list"
        :loading="loading"
        :total="total"
        :page-num="query.pageNum"
        :page-size="query.pageSize"
        :empty-text="emptyText"
        :load-error="loadError"
        :has-filter="hasFilter"
        :is-mobile="isMobile"
        @page-change="handleTableChange"
        @edit="openEdit"
        @start="confirmStart"
        @pause="(row: OutboundTask) => changeTaskStatus(row, 'pause')"
        @finish="confirmFinish"
        @phones="openPhones"
        @remove="confirmRemove"
        @reload="fetchList"
        @reset="resetQuery"
        @create="openCreate"
      />
    </div>

    <OutboundTaskFormDrawer
      v-model:open="formVisible"
      :editing-id="formEditingId"
      :detail="formDetail"
      :routes="routes"
      :line-options="lineOptions"
      :is-mobile="isMobile"
      @saved="fetchList"
    />

    <OutboundPhoneDrawer
      v-model:open="phoneVisible"
      :task="phoneTask"
      :is-mobile="isMobile"
      @changed="fetchList"
    />
  </div>
</template>
