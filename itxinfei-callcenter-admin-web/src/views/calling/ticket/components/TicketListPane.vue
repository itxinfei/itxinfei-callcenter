<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { pageTicket, type Ticket } from '@/apis/ticket'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { getErrorMessage } from '@/utils/error'
import { xfTagType } from '@/consts/status'
import TicketPriorityTag from './TicketPriorityTag.vue'
import TicketStatusTag from './TicketStatusTag.vue'
import { assigneeLabel, formatTime, isFinished, overdueOf, type ActionMode } from './ticket-shared'

const props = defineProps<{
  /** ≤1280 塞不下八列（固定宽 910 + 标题），换卡片列表，避免表格内部横向滚动 */
  isCompactTable: boolean
  operatorId?: number
  userNameMap: Record<number, string>
}>()

const emit = defineEmits<{
  (e: 'create'): void
  (e: 'detail', row: Ticket): void
  (e: 'action', row: Ticket, mode: ActionMode): void
}>()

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
  query.pageSize = 20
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
      operatorId: query.scope === 'all' ? undefined : props.operatorId,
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

onMounted(load)

defineExpose({ load, reload })
</script>

<template>
  <div class="toolbar">
    <el-input
      v-model="query.keyword"
      class="toolbar-search"
      placeholder="工单号 / 标题 / 号码"
      clearable
      @keyup.enter="reload"
    />
    <el-select v-model="query.status" class="toolbar-status" placeholder="全部状态" clearable>
      <el-option :value="1">待派</el-option>
      <el-option :value="2">处理中</el-option>
      <el-option :value="3">已关闭</el-option>
      <el-option :value="4">已作废</el-option>
    </el-select>
    <el-select v-model="query.scope" class="toolbar-status">
      <el-option v-for="(opt, optIdx) in SCOPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
    </el-select>
    <!-- 主操作贴右，与线路、号码等列表页同一位置；「只看超时」跟按钮成组，别悬在筛选和按钮中间 -->
    <div class="toolbar__right">
      <el-checkbox v-model:checked="query.overdue">只看超时</el-checkbox>
      <el-button type="primary" @click="reload">查询</el-button>
      <el-button type="primary" plain @click="emit('create')">新建工单</el-button>
    </div>
  </div>

  <el-table v-if="!isCompactTable" :data="list" v-loading="loading" row-key="id" size="small">
    <el-table-column prop="ticketNo" label="工单号" width="170">
    </el-table-column>
    <el-table-column prop="title" label="标题" show-overflow-tooltip>
    </el-table-column>
    <el-table-column label="客户号码" width="130">
      <template #default="{ row }">
        <span :class="{ muted: !row.phone }">{{ row.phone || '—' }}</span>
      </template>
    </el-table-column>
    <el-table-column label="优先级" width="84">
      <template #default="{ row }">
        <TicketPriorityTag :priority="row.priority" />
      </template>
    </el-table-column>
    <el-table-column label="状态" width="96">
      <template #default="{ row }">
        <TicketStatusTag :status="row.status" />
      </template>
    </el-table-column>
    <el-table-column label="处理人" width="120">
      <template #default="{ row }">
        <span v-if="row.assignee" class="assignee" :title="`用户ID ${row.assignee}`">
          {{ assigneeLabel(row.assignee, userNameMap) }}
        </span>
        <el-tag v-else-if="row.assigneeGroup" :type="xfTagType('blue')">组内待认领</el-tag>
        <span v-else class="muted">未指派</span>
      </template>
    </el-table-column>
    <el-table-column label="SLA 截止" width="150">
      <template #default="{ row }">
        <span>{{ formatTime(row.deadline) || '—' }}</span>
        <el-tag v-if="overdueOf(row)" :type="xfTagType('red')" class="overdue-tag">已超时</el-tag>
      </template>
    </el-table-column>
    <el-table-column label="操作" width="150">
      <template #default="{ row }">
        <div class="action-cell">
          <el-button link size="small" @click="emit('detail', row)">详情</el-button>
          <el-button
            v-if="!isFinished(row.status)"
            link
            size="small"
            @click="emit('action', row, 'assign')"
          >
            派单
          </el-button>
          <el-dropdown v-if="!isFinished(row.status)">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="handle" @click="emit('action', row, 'handle')">登记处理</el-dropdown-item>
                <el-dropdown-item key="close" danger @click="emit('action', row, 'close')">关闭工单</el-dropdown-item>
                <el-dropdown-item key="cancel" danger @click="emit('action', row, 'cancel')">作废工单</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState :description="emptyText">
        <template #action>
          <el-button v-if="loadError" link @click="load">重新加载</el-button>
          <el-button v-else-if="hasFilter" link @click="resetFilter">清空筛选</el-button>
          <el-button v-else type="primary" @click="emit('create')">新建工单</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>

  <template v-if="isCompactTable">
    <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
      <template #item="{ item }">
        <div class="xf-mcard__head">
          <div>
            <div class="xf-mcard__title">{{ item.title }}</div>
            <div class="xf-mcard__sub">{{ item.ticketNo || '—' }} · {{ item.phone || '无号码' }}</div>
          </div>
          <el-space :size="4" :wrap="true">
            <TicketStatusTag :status="item.status" />
            <TicketPriorityTag :priority="item.priority" />
            <el-tag v-if="overdueOf(item)" :type="xfTagType('red')">已超时</el-tag>
          </el-space>
        </div>
        <div class="xf-mcard__rows">
          <div class="xf-mcard__row">
            <label>处理人</label>
            <span>{{ item.assignee ? assigneeLabel(item.assignee, userNameMap) : item.assigneeGroup ? '组内待认领' : '未指派' }}</span>
          </div>
          <div class="xf-mcard__row">
            <label>SLA 截止</label>
            <span>{{ formatTime(item.deadline) || '—' }}</span>
          </div>
        </div>
        <div class="xf-mcard__actions">
          <a @click="emit('detail', item)">详情</a>
          <a v-if="!isFinished(item.status)" @click="emit('action', item, 'assign')">派单</a>
          <el-dropdown v-if="!isFinished(item.status)">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="handle" @click="emit('action', item, 'handle')">登记处理</el-dropdown-item>
                <el-dropdown-item key="close" danger @click="emit('action', item, 'close')">关闭工单</el-dropdown-item>
                <el-dropdown-item key="cancel" danger @click="emit('action', item, 'cancel')">作废工单</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </template>
    </MobileCardList>
  </template>
    <ListPager
    :page-num="query.pageNum"
    :page-size="query.pageSize"
    :total="total"
    @change="onPageChange"
  />
</template>

<style scoped lang="less">
@import './ticket-shared.less';

.toolbar-search {
  width: 220px;
}

.toolbar-status {
  width: 130px;
}
</style>
