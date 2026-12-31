<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  pageSeats,
  removeSeat,
  type Seat
} from '@/apis/seat'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { checkOutSeat } from '@/apis/seatWorkbench'
import { pageUsers } from '@/apis/systemUser'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import SeatBindUserDialog from './components/SeatBindUserDialog.vue'
import SeatCheckInDialog from './components/SeatCheckInDialog.vue'
import SeatCredentialDialog from './components/SeatCredentialDialog.vue'
import SeatExtensionDialog from './components/SeatExtensionDialog.vue'
import SeatForceResetDialog from './components/SeatForceResetDialog.vue'
import SeatFormDialog from './components/SeatFormDialog.vue'
import SeatMobileList from './components/SeatMobileList.vue'
import SeatSkillDialog from './components/SeatSkillDialog.vue'
import SeatStatusDialog from './components/SeatStatusDialog.vue'
import SeatTable from './components/SeatTable.vue'
import SeatToolbar from './components/SeatToolbar.vue'

const loading = ref(false)
/** 接口失败别被当成"还没有坐席" */
const loadError = ref(false)
const list = ref<Seat[]>([])
const total = ref(0)
const { isMobile } = useViewport()

const query = reactive({
  seatNo: '',
  name: '',
  status: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

/** 是否带了筛选条件 */
const hasFilter = computed(
  () =>
    Boolean(query.seatNo) || Boolean(query.name) || query.status !== undefined || query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '坐席列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有坐席，换个条件再试'
      : '还没有坐席，先建一个再绑定分机'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageSeats({ ...query })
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
  query.seatNo = ''
  query.name = ''
  query.status = undefined
  query.enabled = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function handleTableChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

/** SeatToolbar 以整对象 patch 上抛；query 是 const reactive，只能合并不能整体替换 */
function applyQueryPatch(patch: typeof query) {
  Object.assign(query, patch)
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formRecord = ref<Seat | null>(null)

/** 关联系统用户下拉：坐席和登录账号是两层数据，绑上才能校验工单认领归属 */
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

function openCreate() {
  formRecord.value = null
  formVisible.value = true
}

function openEdit(record: Seat) {
  formRecord.value = record
  formVisible.value = true
}

function onFormSaved(payload: {
  id: Id | null
  extensionChanged: boolean
  extension: string
  seatNo: string
  name: string
}) {
  fetchList()
  // 编辑时改了分机，后端会生成新的注册密码，必须立刻把凭据弹出来给现场配置话机
  if (payload.id && payload.extensionChanged) {
    openCredential({ ...payload } as unknown as Seat)
  }
}

function confirmRemove(record: Seat) {
  confirmAction({
    title: '删除坐席',
    okText: '删除',
    content: `确认删除「${record.seatNo} ${record.name}」？坐席仍被路由引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      if (!record.id) return
      try {
        await removeSeat(record.id)
        message.success(`已删除坐席 ${record.seatNo}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* ---------------------------- 签入 / 签出 ----------------------------
 * 坐席建好、分机注册完，下一步必须签入才会进队列接电话；不给这个动作，
 * 用户只能在另一个页面（工作台）里去找自己那行。
 */
const signLoadingId = ref<Id | null>(null)

/** 后端状态：0 离线 / 1 空闲 / 2 通话中 / 3 小休 / 4 话后处理 */
function isOnline(record: Seat) {
  return record.status !== undefined && record.status !== null && record.status !== 0
}

/**
 * 签入要先选外呼线路：签入接口带 lineId，不选就走系统兜底线路。
 * 已签入的坐席这里只会执行签出，换线路得签出再签入（后端也只允许这个顺序）。
 */
const checkInOpen = ref(false)
const checkInSeat = ref<Seat | null>(null)

async function toggleSign(record: Seat) {
  if (!record.id) return
  if (!record.extension) {
    message.warning('坐席还没有绑定分机，先「绑定分机」拿到注册凭据')
    return
  }
  if (!isOnline(record)) {
    checkInSeat.value = record
    checkInOpen.value = true
    return
  }
  signLoadingId.value = record.id
  try {
    await checkOutSeat(record.id)
    message.success(`坐席 ${record.seatNo} 已签出`)
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    signLoadingId.value = null
  }
}

/* ---------------------------- 技能组 --------------------------------
 * 坐席不进技能组，队列来电就派不到他——这一步原来只有技能组页能做，
 * 从坐席这边看不出"这个人到底在不在哪个队列里"。
 */
const skillOpen = ref(false)
const skillSeat = ref<Seat | null>(null)

function openSkills(record: Seat) {
  skillSeat.value = record
  skillOpen.value = true
}

/* ---------------------------- 绑定分机 ---------------------------- */
const extVisible = ref(false)
const extSeat = ref<Seat | null>(null)

/** 分机凭据：绑定成功或点「凭据」时展示 */
const credentialVisible = ref(false)
const credentialSeat = ref<Seat | null>(null)

function openBindExtension(record: Seat) {
  extSeat.value = record
  extVisible.value = true
}

function onExtensionBound(payload: { id: Id; extension: string; seatNo: string; name: string }) {
  openCredential({ ...payload } as unknown as Seat)
  fetchList()
}

function openCredential(record: Seat) {
  if (!record.id) return
  if (!record.extension) {
    message.warning('该坐席还没有绑定分机')
    return
  }
  credentialSeat.value = record
  credentialVisible.value = true
}

/* ---------------------------- 状态切换 ---------------------------- */
const statusVisible = ref(false)
const statusSeat = ref<Seat | null>(null)

function openChangeStatus(record: Seat) {
  statusSeat.value = record
  statusVisible.value = true
}

/* ---------------------------- 强制复位 ----------------------------
 * 坐席卡在「通话中」时，改状态和签出都会被后端拒绝（BUSY 保护），兜底回收又要等满 TTL；
 * 这里给管理员一个即时出口。仅对话机状态为「通话中」的行出现，避免误用。
 */
const forceVisible = ref(false)
const forceSeat = ref<Seat | null>(null)

function openForceReset(record: Seat) {
  forceSeat.value = record
  forceVisible.value = true
}

/* ---------------------------- 绑定系统用户 ----------------------------
 * 换绑/解绑走独立接口：编辑表单虽然也能带 userId，但它会把分机、并发等字段
 * 一起提交，管理员只想换个账号时容易被顺带改掉。
 */
const bindOpen = ref(false)
const bindSeat = ref<Seat | null>(null)

function openBindUser(record: Seat) {
  bindSeat.value = record
  bindOpen.value = true
}

onMounted(() => {
  fetchList()
  loadUserNames()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <SeatToolbar
        :query="query"
        @update:query="applyQueryPatch"
        @search="search"
        @reset="resetQuery"
        @create="openCreate"
      />

      <SeatTable
        :list="list"
        :loading="loading"
        :load-error="loadError"
        :has-filter="hasFilter"
        :empty-text="emptyText"
        :user-name-map="userNameMap"
        :signing-id="signLoadingId"
        @edit="openEdit"
        @sign="toggleSign"
        @bind-extension="openBindExtension"
        @bind-user="openBindUser"
        @skills="openSkills"
        @credential="openCredential"
        @change-status="openChangeStatus"
        @force-reset="openForceReset"
        @remove="confirmRemove"
        @reload="fetchList"
        @reset="resetQuery"
        @create="openCreate"
      />

      <template v-if="isMobile">
        <SeatMobileList
          :items="list"
          :loading="loading"
          :empty-text="emptyText"
          :user-name-map="userNameMap"
          @edit="openEdit"
          @sign="toggleSign"
          @bind-extension="openBindExtension"
          @bind-user="openBindUser"
          @skills="openSkills"
          @credential="openCredential"
          @change-status="openChangeStatus"
          @force-reset="openForceReset"
          @remove="confirmRemove"
        />
      </template>

      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="handleTableChange"
      />
    </div>

    <SeatFormDialog
      :open="formVisible"
      :record="formRecord"
      @update:open="formVisible = $event"
      @saved="onFormSaved"
    />
    <SeatExtensionDialog
      :open="extVisible"
      :seat="extSeat"
      @update:open="extVisible = $event"
      @bound="onExtensionBound"
    />
    <SeatCredentialDialog
      :open="credentialVisible"
      :seat="credentialSeat"
      @update:open="credentialVisible = $event"
    />
    <SeatStatusDialog
      :open="statusVisible"
      :seat="statusSeat"
      @update:open="statusVisible = $event"
      @saved="fetchList"
    />
    <SeatForceResetDialog
      :open="forceVisible"
      :seat="forceSeat"
      @update:open="forceVisible = $event"
      @saved="fetchList"
    />
    <SeatBindUserDialog
      :open="bindOpen"
      :seat="bindSeat"
      :user-name-map="userNameMap"
      @update:open="bindOpen = $event"
      @saved="fetchList"
    />
    <SeatSkillDialog
      :open="skillOpen"
      :seat="skillSeat"
      @update:open="skillOpen = $event"
      @saved="fetchList"
    />
    <SeatCheckInDialog
      :open="checkInOpen"
      :seat="checkInSeat"
      @update:open="checkInOpen = $event"
      @checked-in="fetchList"
    />
  </div>
</template>
