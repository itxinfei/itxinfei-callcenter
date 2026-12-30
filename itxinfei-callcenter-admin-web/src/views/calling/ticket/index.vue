<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getUser } from '@/utils/auth'
import { pageUsers } from '@/apis/systemUser'
import { useViewport } from '@/composables/useViewport'
import type { Ticket } from '@/apis/ticket'
import TicketListPane from './components/TicketListPane.vue'
import TicketCreateDialog from './components/TicketCreateDialog.vue'
import TicketActionDialog from './components/TicketActionDialog.vue'
import TicketDetailDrawer from './components/TicketDetailDrawer.vue'
import type { ActionMode } from './components/ticket-shared'

const { isMobile } = useViewport()
/** ≤1280 塞不下八列（固定宽 910 + 标题），换卡片列表，避免表格内部横向滚动 */
const { isMobile: isCompactTable } = useViewport(1280)

const route = useRoute()
const router = useRouter()
const operator = getUser()?.userId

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

const listPaneRef = ref<InstanceType<typeof TicketListPane> | null>(null)
/** 动作提交后原地刷新（不回第一页） */
function refreshList() {
  listPaneRef.value?.load()
}
/** 新建成功后回第一页 */
function reloadList() {
  listPaneRef.value?.reload()
}

/* ── 新建 ── */
const createVisible = ref(false)

function openCreate() {
  createVisible.value = true
}

/* ── 派单 / 处理 / 关闭 ── */
const actionVisible = ref(false)
const actionMode = ref<ActionMode>('handle')
const actionTicket = ref<Ticket | null>(null)

function openAction(row: Ticket, mode: ActionMode) {
  actionTicket.value = row
  actionMode.value = mode
  actionVisible.value = true
}

/* ── 详情 ── */
const detailVisible = ref(false)
const detailTicketId = ref<Ticket['id'] | undefined>(undefined)

function openDetail(row: Ticket) {
  detailTicketId.value = row.id
  detailVisible.value = true
}

/** 通知中心带 open=<工单ID> 进来，直接开详情并把参数清掉，避免刷新重复弹 */
async function openFromQuery() {
  const openId = route.query.open
  if (!openId) return
  await openDetail({ id: Number(openId) } as Ticket)
  router.replace({ path: '/calling/ticket' })
}

onMounted(() => {
  loadUserNames()
  openFromQuery()
})
</script>

<template>
  <div class="xf-page ticket-page">
    <div class="xf-card xf-card--solid">
      <TicketListPane
        ref="listPaneRef"
        :is-compact-table="isCompactTable"
        :operator-id="operator"
        :user-name-map="userNameMap"
        @create="openCreate"
        @detail="openDetail"
        @action="openAction"
      />
    </div>

    <TicketCreateDialog v-model:open="createVisible" @created="reloadList" />

    <TicketActionDialog
      v-model:open="actionVisible"
      :mode="actionMode"
      :ticket="actionTicket"
      @submitted="refreshList"
    />

    <TicketDetailDrawer v-model:open="detailVisible" :ticket-id="detailTicketId" :is-mobile="isMobile" />
  </div>
</template>

<style scoped lang="less">
.ticket-page {
  gap: var(--xf-gap-md);
}
</style>
