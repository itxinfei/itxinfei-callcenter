<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  changeKnowledgeEnabled,
  pageKnowledges,
  removeKnowledge,
  type KbTriggerType,
  type KnowledgeRow
} from '@/apis/knowledge'
import { pageAgents, type AgentRow } from '@/apis/agent'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import { useViewport } from '@/composables/useViewport'
import KnowledgeFilterBar from './components/KnowledgeFilterBar.vue'
import KnowledgeFormDrawer from './components/KnowledgeFormDrawer.vue'
import KnowledgeMobileList from './components/KnowledgeMobileList.vue'
import KnowledgeRetrieveDialog from './components/KnowledgeRetrieveDialog.vue'
import KnowledgeTableList from './components/KnowledgeTableList.vue'

const { isMobile } = useViewport()
/** 十列固定宽合计 1146，视口要 ≥1420 才放得下，故断点取 1450 */
const { isMobile: isNarrowTable } = useViewport(1450)

const loading = ref(false)
/** 接口失败不当作"还没有知识库" */
const loadError = ref(false)
const list = ref<KnowledgeRow[]>([])
const total = ref(0)
const agents = ref<AgentRow[]>([])
const query = reactive({
  agentId: undefined as Id | undefined,
  name: '',
  source: undefined as number | undefined,
  triggerType: undefined as KbTriggerType | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const agentOptions = computed(() => agents.value.map((item) => ({ label: item.name, value: item.id })))

function agentName(agentId?: Id) {
  if (agentId === undefined || agentId === null) return '—'
  const hit = agents.value.find((item) => String(item.id) === String(agentId))
  return hit?.name ?? String(agentId)
}

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

async function loadAgents() {
  try {
    const res = await pageAgents({ pageNum: 1, pageSize: 100 })
    agents.value = res.data?.list ?? []
  } catch (e) {
    agents.value = []
  }
}

const hasFilter = computed(
  () =>
    Boolean(query.name.trim()) ||
    query.agentId !== undefined ||
    query.source !== undefined ||
    query.triggerType !== undefined ||
    query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '知识库列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有知识库，换个条件再试'
      : '还没有知识库，先建一份领域知识再接进智能体'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageKnowledges({
      ...query,
      name: query.name.trim() || undefined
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
  query.agentId = undefined
  query.name = ''
  query.source = undefined
  query.triggerType = undefined
  query.enabled = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

async function toggleEnabled(record: KnowledgeRow, checked: boolean) {
  try {
    await changeKnowledgeEnabled(record.id, checked)
    record.enabled = checked
    message.success(checked ? '已启用，新会话将装配该知识库' : '已停用，新会话不再装配')
  } catch (e) {
    message.error(getErrorMessage(e))
    fetchList()
  }
}

function confirmRemove(record: KnowledgeRow) {
  confirmAction({
    title: '删除知识库',
    content: `确认删除知识库「${record.name}」？删除后该智能体的实时会话将不再携带这份知识。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeKnowledge(record.id)
        message.success('知识库已删除')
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

const formVisible = ref(false)
const retVisible = ref(false)
const drawerRef = ref<InstanceType<typeof KnowledgeFormDrawer> | null>(null)
const retrieveRef = ref<InstanceType<typeof KnowledgeRetrieveDialog> | null>(null)

function openCreate() {
  drawerRef.value?.openCreate()
}

async function openEdit(record: KnowledgeRow) {
  await drawerRef.value?.openEdit(record)
}

function openRetrieve(record: KnowledgeRow) {
  retrieveRef.value?.openRetrieve(record)
}

onMounted(() => {
  loadAgents()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <KnowledgeFilterBar
        :is-mobile="isMobile"
        :query="query"
        :agent-options="agentOptions"
        :search="search"
        :reset-query="resetQuery"
        :open-create="openCreate"
      />

      <el-alert
 type="info"
 show-icon
 title="拦截器门控走关键词/疑问词命中，不消耗模型调用；工具调用把知识库包装成模型函数，description 就是模型判断是否检索的依据，写清楚适用场景比写漂亮更重要。"
 class="xf-mb-md"
      />

      <KnowledgeTableList
        :is-mobile="isMobile"
        :is-narrow-table="isNarrowTable"
        :list="list"
        :loading="loading"
        :pagination="pagination"
        :empty-text="emptyText"
        :load-error="loadError"
        :has-filter="hasFilter"
        :agent-name="agentName"
        :open-edit="openEdit"
        :toggle-enabled="toggleEnabled"
        :open-retrieve="openRetrieve"
        :confirm-remove="confirmRemove"
        :fetch-list="fetchList"
        :reset-query="resetQuery"
        :open-create="openCreate"
        :on-table-change="onTableChange"
      />

      <KnowledgeMobileList
        :is-mobile="isMobile"
        :list="list"
        :loading="loading"
        :empty-text="emptyText"
        :agent-name="agentName"
        :open-edit="openEdit"
        :toggle-enabled="toggleEnabled"
        :open-retrieve="openRetrieve"
        :confirm-remove="confirmRemove"
      />
    </div>

    <KnowledgeFormDrawer
      ref="drawerRef"
      v-model:open="formVisible"
      :is-mobile="isMobile"
      :agent-options="agentOptions"
      @saved="fetchList"
    />

    <KnowledgeRetrieveDialog
      ref="retrieveRef"
      v-model:open="retVisible"
    />
  </div>
</template>
