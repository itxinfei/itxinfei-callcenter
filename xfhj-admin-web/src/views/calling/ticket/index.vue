<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import {
  TICKET_ACTION_LABELS,
  TICKET_PRIORITY_COLORS,
  TICKET_PRIORITY_LABELS,
  TICKET_STATUS_COLORS,
  TICKET_STATUS_LABELS,
  assignGroupTicket,
  assignTicket,
  closeTicket,
  createTicket,
  getTicketDetail,
  handleTicket,
  pageTicket,
  type Ticket,
  type TicketLog
} from '@/apis/ticket'
import { getUser } from '@/utils/auth'
import { CUSTOMER_LEVEL_COLORS, CUSTOMER_LEVEL_LABELS, type Customer } from '@/apis/customer'
import { listSkillGroups } from '@/apis/skill'
import { pageUsers } from '@/apis/systemUser'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail, reset: resetFieldErrors, status, help } = useFieldErrors()

const { isMobile } = useViewport()
/** ≤1280 塞不下八列（固定宽 910 + 标题），换卡片列表，避免表格内部横向滚动 */
const { isMobile: isCompactTable } = useViewport(1280)

const route = useRoute()
const router = useRouter()
const operator = getUser()?.userId
const loading = ref(false)
/** 接口失败不当作"还没有工单" */
const loadError = ref(false)
const list = ref<Ticket[]>([])
const total = ref(0)
const query = reactive({
  keyword: '',
  status: undefined as number | undefined,
  overdue: false,
  /** 可见范围：all 全部 / mine 我的 / group 我们组待认领 */
  scope: 'all',
  pageNum: 1,
  pageSize: 20
})

const SCOPE_OPTIONS = [
  { label: '全部工单', value: 'all' },
  { label: '我的工单', value: 'mine' },
  { label: '我们组待认领', value: 'group' }
]

const columns = [
  { title: '工单号', dataIndex: 'ticketNo', width: 170 },
  { title: '标题', dataIndex: 'title', ellipsis: true },
  { title: '客户号码', dataIndex: 'phone', width: 130 },
  { title: '优先级', key: 'priority', width: 84 },
  { title: '状态', key: 'status', width: 96 },
  { title: '处理人', key: 'assignee', width: 110 },
  { title: 'SLA 截止', key: 'deadline', width: 170 },
  { title: '操作', key: 'action', width: 150 }
]

const hasFilter = computed(
  () =>
    Boolean(query.keyword.trim()) ||
    query.status !== undefined ||
    query.overdue === true ||
    query.scope !== 'all'
)

const emptyText = computed(() =>
  loadError.value
    ? '工单列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有工单，换个条件或看全部工单'
      : '还没有工单，来电里说的问题都能记成一条'
)

function resetFilter() {
  query.keyword = ''
  query.status = undefined
  query.overdue = false
  query.scope = 'all'
  query.pageNum = 1
  reload()
}

async function load() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageTicket({
      keyword: query.keyword.trim() || undefined,
      status: query.status,
      overdue: query.overdue || undefined,
      scope: query.scope,
      operatorId: query.scope === 'all' ? undefined : operator,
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

function onPageChange(page: number, size = query.pageSize) {
  query.pageNum = page
  query.pageSize = size
  load()
}

function overdueOf(row: Ticket) {
  return row.status !== 3 && row.deadline ? dayjs(row.deadline).isBefore(dayjs()) : false
}

function formatTime(value?: string) {
  return value ? dayjs(value).format('MM-DD HH:mm') : '—'
}

/* ── 新建 ── */
const createVisible = ref(false)
const creating = ref(false)
const createForm = reactive({
  title: '',
  content: '',
  phone: '',
  category: '',
  priority: 2,
  assignee: undefined as number | undefined
})

function openCreate() {
  resetFieldErrors()
  createForm.title = ''
  createForm.content = ''
  createForm.phone = ''
  createForm.category = ''
  createForm.priority = 2
  createForm.assignee = undefined
  searchUsers('')
  createVisible.value = true
}

async function submitCreate() {
  if (!createForm.title.trim()) return fail('title', '标题不能为空')
  resetFieldErrors()
  creating.value = true
  try {
    await createTicket(
      {
        title: createForm.title.trim(),
        content: createForm.content,
        phone: createForm.phone.trim(),
        category: createForm.category.trim(),
        priority: createForm.priority,
        assignee: createForm.assignee,
        source: 2
      },
      operator
    )
    message.success('工单已创建')
    createVisible.value = false
    reload()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    creating.value = false
  }
}

/* ── 派单 / 处理 / 关闭 ── */
type ActionMode = 'assign' | 'handle' | 'close'
const actionVisible = ref(false)
const actionSaving = ref(false)
const actionMode = ref<ActionMode>('handle')
const actionTicket = ref<Ticket | null>(null)
const actionRemark = ref('')
const actionAssignee = ref<number | undefined>(undefined)
/* 派单目标：派人还是派给组。已经指派到人的单子只能改派人，不允许再挂组 */
const assignMode = ref<'user' | 'group'>('user')
const actionGroup = ref<number | undefined>(undefined)
const userOptions = ref<{ label: string; value: number }[]>([])
const groupOptions = ref<{ label: string; value: number }[]>([])

async function searchUsers(keyword: string) {
  try {
    const res = await pageUsers({ nickName: keyword || undefined, pageSize: 20 })
    userOptions.value = (res.data?.list ?? []).map((user) => ({
      label: user.nickName || user.loginId,
      value: Number(user.id)
    }))
  } catch {
    userOptions.value = []
  }
}

async function loadGroups() {
  try {
    const res = await listSkillGroups()
    groupOptions.value = (res.data ?? []).map((group) => ({
      label: group.name,
      value: Number(group.id)
    }))
  } catch {
    groupOptions.value = []
  }
}

const actionTitleMap: Record<ActionMode, string> = {
  assign: '派单',
  handle: '登记处理',
  close: '关闭工单'
}

/** 主按钮文案跟着当前动作走，不固定写"确定" */
const actionOkText = computed(() => {
  if (actionMode.value === 'assign') return '派单'
  if (actionMode.value === 'close') return '关闭'
  return '保存'
})

function openAction(row: Ticket, mode: ActionMode) {
  resetFieldErrors()
  actionTicket.value = row
  actionMode.value = mode
  actionRemark.value = ''
  actionAssignee.value = row.assignee
  actionGroup.value = row.assigneeGroup
  assignMode.value = row.assignee ? 'user' : row.assigneeGroup ? 'group' : 'user'
  if (mode === 'assign') {
    searchUsers('')
    loadGroups()
  }
  actionVisible.value = true
}

async function submitAction() {
  if (!actionTicket.value) return
  const id = actionTicket.value.id
  actionSaving.value = true
  try {
    if (actionMode.value === 'assign') {
      if (assignMode.value === 'user') {
        if (!actionAssignee.value) return fail('assignee', '请选择处理人')
        await assignTicket(id, actionAssignee.value, operator)
      } else {
        if (!actionGroup.value) return fail('group', '请选择处理组')
        await assignGroupTicket(id, actionGroup.value, operator)
      }
    } else if (actionMode.value === 'close') {
      if (!actionRemark.value.trim()) return fail('remark', '关闭必须写处理结果')
      await closeTicket(id, actionRemark.value.trim(), operator)
    } else {
      await handleTicket(id, actionRemark.value.trim(), operator)
    }
    message.success(
      actionMode.value === 'assign'
        ? assignMode.value === 'user'
          ? '工单已派给处理人'
          : '工单已派给技能组'
        : actionMode.value === 'close'
          ? '工单已关闭'
          : '处理进展已登记'
    )
    actionVisible.value = false
    load()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actionSaving.value = false
  }
}

/* ── 详情 ── */
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<{ ticket: Ticket; logs: TicketLog[]; customer?: Customer | null } | null>(null)

async function openDetail(row: Ticket) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    const res = await getTicketDetail(row.id)
    detail.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    detailLoading.value = false
  }
}

/** 工单只存 assignee 用户 ID，列表要显示人名：一次性拉一份用户表建映射，查不到就退回 #ID */
const userNameMap = ref<Record<number, string>>({})

async function loadUserNames() {
  try {
    const res = await pageUsers({ pageSize: 200 })
    const map: Record<number, string> = {}
    for (const user of res.data?.list ?? []) {
      map[Number(user.id)] = user.nickName || user.loginId
    }
    userNameMap.value = map
  } catch {
    userNameMap.value = {}
  }
}

function assigneeLabel(id?: number | null) {
  if (!id) return ''
  return userNameMap.value[Number(id)] || `#${id}`
}

/** 通知中心带 open=<工单ID> 进来，直接开详情并把参数清掉，避免刷新重复弹 */
async function openFromQuery() {
  const openId = route.query.open
  if (!openId) return
  await openDetail({ id: Number(openId) } as Ticket)
  router.replace({ path: '/calling/ticket' })
}

onMounted(() => {
  load()
  loadUserNames()
  openFromQuery()
})
</script>

<template>
  <div class="xf-page ticket-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-space wrap>
          <a-input
            v-model:value="query.keyword"
            class="toolbar-search"
            placeholder="工单号 / 标题 / 号码"
            allow-clear
            @press-enter="reload"
          />
          <a-select v-model:value="query.status" class="toolbar-status" placeholder="全部状态" allow-clear>
            <a-select-option :value="1">待派</a-select-option>
            <a-select-option :value="2">处理中</a-select-option>
            <a-select-option :value="3">已关闭</a-select-option>
          </a-select>
          <a-select v-model:value="query.scope" class="toolbar-status" :options="SCOPE_OPTIONS" />
          <a-checkbox v-model:checked="query.overdue">只看超时</a-checkbox>
          <a-button type="primary" @click="reload">查询</a-button>
          <a-button type="primary" ghost @click="openCreate">新建工单</a-button>
        </a-space>
      </div>

      <a-table
        v-if="!isCompactTable"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        row-key="id"
        size="small"
        :pagination="{
          current: query.pageNum,
          pageSize: query.pageSize,
          total,
          showSizeChanger: true,
          showTotal: (value: number) => `共 ${value} 条`
        }"
        @change="(pagination: { current?: number; pageSize?: number }) => onPageChange(pagination.current ?? 1, pagination.pageSize ?? 20)"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'priority'">
            <a-tag :color="TICKET_PRIORITY_COLORS[record.priority ?? 2]">
              {{ TICKET_PRIORITY_LABELS[record.priority ?? 2] }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="TICKET_STATUS_COLORS[record.status ?? 1]">
              {{ TICKET_STATUS_LABELS[record.status ?? 1] }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'assignee'">
            <span v-if="record.assignee">{{ assigneeLabel(record.assignee) }}</span>
            <a-tag v-else-if="record.assigneeGroup" color="blue">组内待认领</a-tag>
            <span v-else class="muted">未指派</span>
          </template>
          <template v-else-if="column.key === 'deadline'">
            <span>{{ formatTime(record.deadline) }}</span>
            <a-tag v-if="overdueOf(record)" color="red" class="overdue-tag">已超时</a-tag>
          </template>
          <template v-else-if="column.key === 'action'">
            <div class="action-cell">
              <a-button type="link" size="small" @click="openDetail(record)">详情</a-button>
              <a-button
                v-if="record.status !== 3"
                type="link"
                size="small"
                @click="openAction(record, 'assign')"
              >
                派单
              </a-button>
              <a-dropdown v-if="record.status !== 3">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="handle" @click="openAction(record, 'handle')">登记处理</a-menu-item>
                    <a-menu-item key="close" danger @click="openAction(record, 'close')">关闭工单</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </div>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="load">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetFilter">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建工单</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.title }}</div>
                <div class="xf-mcard__sub">{{ item.ticketNo || '—' }} · {{ item.phone || '无号码' }}</div>
              </div>
              <a-space direction="vertical" align="end" :size="4">
                <a-tag :color="TICKET_STATUS_COLORS[item.status ?? 1]">
                  {{ TICKET_STATUS_LABELS[item.status ?? 1] }}
                </a-tag>
                <a-tag :color="TICKET_PRIORITY_COLORS[item.priority ?? 2]">
                  {{ TICKET_PRIORITY_LABELS[item.priority ?? 2] }}
                </a-tag>
                <a-tag v-if="overdueOf(item)" color="red">已超时</a-tag>
              </a-space>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>处理人</label>
                <span>{{ item.assignee ? assigneeLabel(item.assignee) : item.assigneeGroup ? '组内待认领' : '未指派' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>SLA 截止</label>
                <span>{{ formatTime(item.deadline) }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openDetail(item)">详情</a>
              <a v-if="item.status !== 3" @click="openAction(item, 'assign')">派单</a>
              <a-dropdown v-if="item.status !== 3">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="handle" @click="openAction(item, 'handle')">登记处理</a-menu-item>
                    <a-menu-item key="close" danger @click="openAction(item, 'close')">关闭工单</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="(page: number) => onPageChange(page)"
        />
      </template>
    </div>

    <a-modal
      v-model:open="createVisible"
      title="新建工单"
      width="640px"
      :confirm-loading="creating"
      ok-text="保存"
      @ok="submitCreate"
    >
      <a-form layout="vertical">
        <a-form-item label="标题" required :validate-status="status('title')" :help="help('title')">
          <a-input v-model:value="createForm.title" placeholder="例如：客户要求补发发票" />
        </a-form-item>
        <a-form-item label="问题描述">
          <a-textarea v-model:value="createForm.content" :rows="3" placeholder="客户说了什么、承诺了什么" />
        </a-form-item>
        <a-form-item label="客户号码">
          <a-input v-model:value="createForm.phone" placeholder="可留空" />
        </a-form-item>
        <a-form-item label="分类">
          <a-input v-model:value="createForm.category" placeholder="例如：售后 / 账务" />
        </a-form-item>
        <a-form-item label="优先级">
          <a-radio-group v-model:value="createForm.priority">
            <a-radio :value="1">低（24 小时）</a-radio>
            <a-radio :value="2">中（8 小时）</a-radio>
            <a-radio :value="3">高（2 小时）</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="处理人（留空进待派）">
          <a-select
            v-model:value="createForm.assignee"
            show-search
            :filter-option="false"
            placeholder="输入姓名搜索"
            :options="userOptions"
            allow-clear
            @search="searchUsers"
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal
      width="480px"
      v-model:open="actionVisible"
      :title="actionTitleMap[actionMode]"
      :confirm-loading="actionSaving"
      :ok-text="actionOkText"
      @ok="submitAction"
    >
      <a-form layout="vertical">
        <a-form-item v-if="actionMode === 'assign'" label="派给">
          <a-radio-group v-model:value="assignMode" :disabled="!!actionTicket?.assignee">
            <a-radio value="user">派给人</a-radio>
            <a-radio value="group">派给组（组内谁都能认领）</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item
          v-if="actionMode === 'assign' && assignMode === 'user'"
          label="处理人"
          required
          :validate-status="status('assignee')"
          :help="help('assignee')"
        >
          <a-select
            v-model:value="actionAssignee"
            show-search
            :filter-option="false"
            placeholder="输入姓名搜索"
            :options="userOptions"
            @search="searchUsers"
          />
        </a-form-item>
        <a-form-item
          v-if="actionMode === 'assign' && assignMode === 'group'"
          label="处理组"
          required
          :validate-status="status('group')"
          :help="help('group')"
        >
          <a-select v-model:value="actionGroup" placeholder="选择技能组" :options="groupOptions" />
        </a-form-item>
        <a-form-item
          v-if="actionMode !== 'assign'"
          :label="actionMode === 'close' ? '处理结果' : '处理进展'"
          :required="actionMode === 'close'"
          :validate-status="status('remark')"
          :help="help('remark')"
        >
          <a-textarea v-model:value="actionRemark" :rows="3" />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-drawer v-model:open="detailVisible" title="工单详情" placement="right" :width="isMobile ? '100%' : 480">
      <a-spin :spinning="detailLoading">
        <template v-if="detail?.ticket">
          <div class="detail-title">{{ detail.ticket.title }}</div>
          <div class="detail-meta">{{ detail.ticket.ticketNo }} · {{ TICKET_STATUS_LABELS[detail.ticket.status ?? 1] }}</div>
          <div class="detail-meta">客户 {{ detail.ticket.phone || '—' }}</div>
          <div class="detail-meta">SLA {{ formatTime(detail.ticket.deadline) }}</div>
          <div v-if="detail.customer" class="customer-card">
            <div class="customer-head">
              <span class="customer-name">{{ detail.customer.name || '未命名客户' }}</span>
              <a-tag :color="CUSTOMER_LEVEL_COLORS[detail.customer.level ?? 1]">
                {{ CUSTOMER_LEVEL_LABELS[detail.customer.level ?? 1] }}
              </a-tag>
            </div>
            <div v-if="detail.customer.company" class="customer-line">{{ detail.customer.company }}</div>
            <div v-if="detail.customer.tags" class="customer-tags">{{ detail.customer.tags }}</div>
            <div v-if="detail.customer.remark" class="customer-remark">{{ detail.customer.remark }}</div>
            <div class="customer-line">
              累计通话 {{ detail.customer.totalCalls ?? 0 }} 次 · 接通 {{ detail.customer.connectedCalls ?? 0 }} 次
            </div>
          </div>
          <div v-else class="customer-empty">这单还没挂客户档案，可在「客户档案」按号码补建</div>
          <div v-if="detail.ticket.content" class="detail-block">{{ detail.ticket.content }}</div>
          <div class="detail-section">流转记录</div>
          <div v-for="log in detail.logs" :key="log.id" class="log-row">
            <div class="log-head">
              <span>{{ TICKET_ACTION_LABELS[log.action] || log.action }}</span>
              <span>{{ formatTime(log.createTime) }}</span>
            </div>
            <div v-if="log.remark" class="log-remark">{{ log.remark }}</div>
          </div>
          <EmptyState v-if="!detail.logs.length" description="没有流转记录" />
        </template>
        <EmptyState v-else description="暂无数据" />
      </a-spin>
    </a-drawer>
  </div>
</template>

<style scoped lang="less">
.ticket-page {
  gap: var(--xf-gap-md);
}

.toolbar-search {
  width: 220px;
}

.toolbar-status {
  width: 130px;
}

.overdue-tag {
  margin-left: var(--xf-gap-xs);
}

.muted {
  color: var(--xf-text-3);
}

.detail-title {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.detail-meta {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.detail-block {
  margin-top: var(--xf-gap-md);
  padding: var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.detail-section {
  margin: var(--xf-gap-lg) 0 var(--xf-gap-xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.customer-card {
  margin-top: var(--xf-gap-md);
  padding: var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
}

.customer-head {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.customer-name {
  font-size: var(--xf-font-sm);
  font-weight: 600;
  color: var(--xf-text-1);
}

.customer-line {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.customer-tags {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-primary);
}

.customer-remark {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
  word-break: break-all;
}

.customer-empty {
  margin-top: var(--xf-gap-md);
  padding: var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.log-row {
  padding: var(--xf-gap-xs) 0;
  border-bottom: 1px solid var(--xf-border);
}

.log-head {
  display: flex;
  justify-content: space-between;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.log-remark {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}
</style>