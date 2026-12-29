<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  changeIvrFlowStatus,
  deleteIvrFlow,
  pageIvrFlows,
  type IvrFlowItem
} from '@/apis/ivrFlow'
import { getErrorMessage } from '@/utils/error'
import { useViewport } from '@/composables/useViewport'
import FlowEditorDrawer from './components/FlowEditorDrawer.vue'
import FlowFilterBar from './components/FlowFilterBar.vue'
import FlowMobileList from './components/FlowMobileList.vue'
import FlowTableList from './components/FlowTableList.vue'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「路由编码/配置类型/主叫正则/被叫正则」 */
const { isMobile: isNarrowTable } = useViewport(1200)

const loading = ref(false)
/** 接口失败不当作"还没有流程" */
const loadError = ref(false)
const list = ref<IvrFlowItem[]>([])
const total = ref(0)
const query = reactive({
  routeCode: '',
  routeName: '',
  process: undefined as number | undefined,
  type: undefined as number | undefined,
  status: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

const hasFilter = computed(
  () =>
    Boolean(query.routeCode.trim()) ||
    Boolean(query.routeName.trim()) ||
    query.process !== undefined ||
    query.type !== undefined ||
    query.status !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '流程列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有流程，换个条件再试'
      : '还没有 IVR 流程，来电先走哪一步由它决定'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageIvrFlows({
      ...query,
      routeCode: query.routeCode.trim() || undefined,
      routeName: query.routeName.trim() || undefined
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
  query.routeCode = ''
  query.routeName = ''
  query.process = undefined
  query.type = undefined
  query.status = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

const editorOpen = ref(false)
const editorRef = ref<InstanceType<typeof FlowEditorDrawer> | null>(null)

function openCreate() {
  editorRef.value?.openCreate()
}

async function openEdit(record: IvrFlowItem) {
  await editorRef.value?.openEdit(record)
}

function confirmToggle(record: IvrFlowItem) {
  const next = record.status === false
  confirmAction({
    title: next ? '启用流程' : '停用流程',
    content: `确认${next ? '启用' : '停用'}「${record.routeName}」？停用后该流程不会再被呼叫入口选中。`,
    okText: next ? '启用' : '停用',
    okType: next ? 'primary' : 'danger',
    async onOk() {
      try {
        await changeIvrFlowStatus(record.id, next)
        message.success(`${next ? '已启用' : '已停用'}流程「${record.routeName}」`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function confirmRemove(record: IvrFlowItem) {
  confirmAction({
    title: '删除流程',
    content: `确认删除「${record.routeName}」？该流程配置会一并删除，不可恢复。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteIvrFlow(record.id)
        message.success(`已删除流程「${record.routeName}」`)
        if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <FlowFilterBar
        :is-mobile="isMobile"
        :query="query"
        :search="search"
        :reset-query="resetQuery"
        :open-create="openCreate"
      />
      <FlowTableList
        :is-mobile="isMobile"
        :is-narrow-table="isNarrowTable"
        :list="list"
        :loading="loading"
        :pagination="pagination"
        :empty-text="emptyText"
        :load-error="loadError"
        :has-filter="hasFilter"
        :open-edit="openEdit"
        :confirm-toggle="confirmToggle"
        :confirm-remove="confirmRemove"
        :fetch-list="fetchList"
        :reset-query="resetQuery"
        :open-create="openCreate"
        :on-table-change="onTableChange"
      />
      <FlowMobileList
        :is-mobile="isMobile"
        :list="list"
        :loading="loading"
        :empty-text="emptyText"
        :open-edit="openEdit"
        :confirm-toggle="confirmToggle"
        :confirm-remove="confirmRemove"
      />
    </div>

    <FlowEditorDrawer
      ref="editorRef"
      v-model:open="editorOpen"
      :is-mobile="isMobile"
      @saved="fetchList"
    />
  </div>
</template>
