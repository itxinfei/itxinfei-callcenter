<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  changeAgentStatus,
  listAgentModels,
  pageAgents,
  removeAgent,
  type AgentModelOption,
  type AgentRow
} from '@/apis/agent'
import { getAiStatus } from '@/apis/model'
import { getErrorMessage } from '@/utils/error'
import { useViewport } from '@/composables/useViewport'
import AgentFilterBar from './components/AgentFilterBar.vue'
import AgentDetailDrawer from './components/AgentDetailDrawer.vue'
import AgentFormDrawer from './components/AgentFormDrawer.vue'
import AgentMobileList from './components/AgentMobileList.vue'
import AgentTableList from './components/AgentTableList.vue'
import ListPager from '@/components/ListPager.vue'

const loading = ref(false)
/** 接口失败不当作"还没有智能体" */
const loadError = ref(false)
const list = ref<AgentRow[]>([])
const total = ref(0)
const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「模型/音色」，剩下的各列够单行 */
const { isMobile: isNarrowTable } = useViewport(1200)
const models = ref<AgentModelOption[]>([])
/** 后端是否装载了大模型客户端；false 时页面给配置引导，而不是让用户以为是功能坏了 */
const aiConfigured = ref(true)

const query = reactive({
  name: '',
  provider: '',
  status: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const providerOptions = computed(() =>
  Array.from(new Set(models.value.map((item) => item.provider).filter(Boolean))).map((provider) => ({
    label: provider,
    value: provider
  }))
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

const hasFilter = computed(
  () => Boolean(query.name.trim()) || Boolean(query.provider.trim()) || query.status !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '智能体列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有智能体，换个条件再试'
      : '还没有智能体，一个智能体对应一条接听策略'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageAgents({ ...query })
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

async function loadModels() {
  try {
    const res = await listAgentModels()
    models.value = res.data ?? []
  } catch (e) {
    models.value = []
    message.error(getErrorMessage(e))
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.provider = ''
  query.status = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function handleTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formDrawerRef = ref<InstanceType<typeof AgentFormDrawer> | null>(null)

function openCreate() {
  formDrawerRef.value?.openCreate()
}

async function openEdit(record: AgentRow) {
  await formDrawerRef.value?.openEdit(record)
}

/* ---------------------------- 配置详情 ---------------------------- */
const detailVisible = ref(false)
const detailDrawerRef = ref<InstanceType<typeof AgentDetailDrawer> | null>(null)

function openDetail(record: AgentRow) {
  detailDrawerRef.value?.openDetail(record)
}

function confirmRemove(record: AgentRow) {
  confirmAction({
    title: '删除智能体',
    okText: '删除',
    content: `确认删除「${record.name}」？该智能体下的技能与知识库配置会一并删除。`,
    okType: 'danger',
    onOk: async () => {
      if (!record.id) return
      try {
        await removeAgent(record.id)
        message.success('智能体已删除')
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function confirmToggleStatus(record: AgentRow) {
  const next = !record.status
  confirmAction({
    title: next ? '启用智能体' : '停用智能体',
    content: next
      ? `启用后新的呼入会重新分配「${record.name}」。`
      : `停用后新呼入不再分配「${record.name}」，正在进行的会话不受影响。`,
    okText: next ? '启用' : '停用',
    okType: next ? 'primary' : 'danger',
    onOk: () => toggleStatus(record, next)
  })
}

async function toggleStatus(record: AgentRow, status: boolean) {
  if (!record.id) return
  try {
    const res = await changeAgentStatus(record.id, status)
    if (res.data === false) {
      message.warning('状态未变更')
      return
    }
    record.status = status
    message.success(status ? '智能体已启用' : '智能体已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

async function loadAiStatus() {
  try {
    const res = await getAiStatus()
    aiConfigured.value = res.data?.configured !== false
  } catch {
    // 状态接口异常不影响页面主流程，按「已配置」处理，避免误报
    aiConfigured.value = true
  }
}

onMounted(() => {
  loadAiStatus()
  loadModels()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <AgentFilterBar
        :is-mobile="isMobile"
        :query="query"
        :provider-options="providerOptions"
        :search="search"
        :reset-query="resetQuery"
        :open-create="openCreate"
      />

      <el-alert
 v-if="!aiConfigured"
 class="model-alert"
 type="info"
 show-icon
 title="当前部署未接入大模型，AI 节点走规则兜底"
 description="话务、坐席、工单、话单、报表全部照常运行，只有意图识别、情绪分析、槽位抽取退化为规则匹配。在 .env.vm 填好 DASHSCOPE_API_KEY 重启即可自动启用，代码不用改。"
      />

      <el-alert
 v-if="!models.length"
 class="model-alert"
 type="warning"
 show-icon
 title="还没有可用模型"
 description="智能体必须绑定模型，请先在底座「模型配置」里维护模型与音色，再回来创建智能体。"
      />

      <AgentTableList
        :is-mobile="isMobile"
        :is-narrow-table="isNarrowTable"
        :list="list"
        :loading="loading"
        :pagination="pagination"
        :empty-text="emptyText"
        :load-error="loadError"
        :has-filter="hasFilter"
        :open-edit="openEdit"
        :open-detail="openDetail"
        :confirm-toggle-status="confirmToggleStatus"
        :confirm-remove="confirmRemove"
        :fetch-list="fetchList"
        :reset-query="resetQuery"
        :open-create="openCreate"
        :on-table-change="handleTableChange"
      />

      <AgentMobileList
        :is-mobile="isMobile"
        :list="list"
        :loading="loading"
        :empty-text="emptyText"
        :open-edit="openEdit"
        :open-detail="openDetail"
        :confirm-toggle-status="confirmToggleStatus"
        :confirm-remove="confirmRemove"
      />

      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="handleTableChange"
      />
    </div>

    <AgentFormDrawer
      ref="formDrawerRef"
      v-model:open="formVisible"
      :is-mobile="isMobile"
      :models="models"
      @saved="fetchList"
    />

    <AgentDetailDrawer
      ref="detailDrawerRef"
      v-model:open="detailVisible"
      :is-mobile="isMobile"
    />
  </div>
</template>

<style scoped lang="less">
.model-alert {
  margin-bottom: var(--xf-gap-md);
}
</style>
