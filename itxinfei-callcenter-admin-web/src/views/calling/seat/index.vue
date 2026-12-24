<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import {
  bindSeatExtension,
  bindSeatUser,
  changeSeatStatus,
  createSeat,
  forceResetSeat,
  getSeatExtension,
  pageSeats,
  removeSeat,
  resetSeatExtensionPassword,
  SEAT_STATUS_OPTIONS,
  SEAT_TYPE_OPTIONS,
  unbindSeatUser,
  updateSeat,
  type ExtensionCredential,
  type Seat
} from '@/apis/seat'
import { getErrorMessage } from '@/utils/error'
import { checkInSeat, checkOutSeat } from '@/apis/seatWorkbench'
import {
  assignSkillSeats,
  listSkillGroups,
  listSkillSeats,
  removeSkillSeat,
  type SkillGroup
} from '@/apis/skill'
import { pageUsers } from '@/apis/systemUser'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { SEAT_STATUS_COLOR, enabledTagColor, xfTagType } from '@/consts/status'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const loading = ref(false)
/** 接口失败别被当成"还没有坐席" */
const loadError = ref(false)
const list = ref<Seat[]>([])
const total = ref(0)
const { isMobile } = useViewport()
/** ≤1200 收掉两列次要信息，保证桌面/小屏都不出表格内部横向滚动条 */
const { isMobile: isCompact } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出列表 */
const filtersOpen = ref(false)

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
  total: total.value,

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
  fetchList()
}

function handleTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const editingExtension = ref('')
/** 编辑前的关联用户，用来判断这次是不是把绑定清掉了 */
const editingUserId = ref<Id | undefined>(undefined)
const form = reactive<Seat>({
  seatNo: '',
  name: '',
  extension: '',
  seatType: 1,
  maxConcurrent: 1,
  enabled: true
})

/** 关联系统用户下拉：坐席和登录账号是两层数据，绑上才能校验工单认领归属 */
const userOptions = ref<{ label: string; value: number }[]>([])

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

/** 列表要显示绑的是哪个登录账号：一次性拉用户表建映射，查不到退回 #ID */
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

function userLabel(id?: Id | null) {
  if (!id) return ''
  return userNameMap.value[Number(id)] || `#${id}`
}

function openCreate() {
  editingId.value = null
  editingExtension.value = ''
  editingUserId.value = undefined
  resetFieldErrors()
  Object.assign(form, {
    seatNo: '',
    name: '',
    extension: '',
    seatType: 1,
    maxConcurrent: 1,
    enabled: true,
    userId: undefined
  })
  searchUsers('')
  formVisible.value = true
}

function openEdit(record: Seat) {
  editingId.value = record.id ?? null
  editingExtension.value = record.extension ?? ''
  editingUserId.value = record.userId
  resetFieldErrors()
  Object.assign(form, {
    seatNo: record.seatNo,
    name: record.name,
    extension: record.extension ?? '',
    seatType: record.seatType ?? 1,
    maxConcurrent: record.maxConcurrent ?? 1,
    enabled: record.enabled !== false,
    userId: record.userId
  })
  searchUsers('')
  formVisible.value = true
}

async function submitForm() {
  if (!form.seatNo?.trim()) return failField('seatNo', '工号不能为空')
  if (!form.name?.trim()) return failField('name', '姓名不能为空')
  resetFieldErrors()
  formLoading.value = true
  try {
    const previousExtension = editingExtension.value
    if (editingId.value) {
      await updateSeat({ ...form, id: editingId.value })
      // 编辑接口把 null 当"不修改"，清空关联用户只能靠解绑接口
      if (editingUserId.value && !form.userId) {
        await unbindSeatUser(editingId.value)
      }
    } else {
      await createSeat({ ...form })
    }
    message.success(editingId.value ? `已更新坐席 ${form.seatNo}` : `已新增坐席 ${form.seatNo}`)
    formVisible.value = false
    fetchList()
    // 编辑时改了分机，后端会生成新的注册密码，必须立刻把凭据弹出来给现场配置话机
    if (editingId.value && previousExtension && previousExtension !== (form.extension ?? '')) {
      await openCredential({ ...form, id: editingId.value })
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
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

async function toggleSign(record: Seat) {
  if (!record.id) return
  if (!record.extension) {
    message.warning('坐席还没有绑定分机，先「绑定分机」拿到注册凭据')
    return
  }
  signLoadingId.value = record.id
  try {
    if (isOnline(record)) {
      await checkOutSeat(record.id)
      message.success(`坐席 ${record.seatNo} 已签出`)
    } else {
      await checkInSeat(record.id)
      message.success(`坐席 ${record.seatNo} 已签入，可以去工作台接打电话`)
    }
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
const skillLoading = ref(false)
const skillSaving = ref(false)
const skillLoadError = ref(false)
const skillGroups = ref<SkillGroup[]>([])
const skillSeat = ref<Seat | null>(null)
const skillChecked = ref<string[]>([])
/** 打开时该坐席已在的组，保存时用来算差异 */
const skillOrigin = ref<string[]>([])

async function openSkills(record: Seat) {
  if (!record.id) return
  skillSeat.value = record
  skillOpen.value = true
  skillLoadError.value = false
  skillChecked.value = []
  skillOrigin.value = []
  skillLoading.value = true
  try {
    const res = await listSkillGroups()
    skillGroups.value = res.data ?? []
    const seatId = String(record.id)
    const members = await Promise.all(
      skillGroups.value
        .filter((group) => group.id !== undefined)
        .map(async (group) => {
          try {
            const seats = await listSkillSeats(group.id as Id)
            return { id: String(group.id), member: (seats.data ?? []).some((item) => String(item.seatId) === seatId) }
          } catch {
            return { id: String(group.id), member: false }
          }
        })
    )
    const joined = members.filter((item) => item.member).map((item) => item.id)
    skillChecked.value = joined
    skillOrigin.value = [...joined]
  } catch (e) {
    skillLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    skillLoading.value = false
  }
}

async function submitSkills() {
  const seatId = skillSeat.value?.id
  if (!seatId) return
  skillSaving.value = true
  try {
    for (const group of skillGroups.value) {
      if (group.id === undefined) continue
      const key = String(group.id)
      const want = skillChecked.value.includes(key)
      const had = skillOrigin.value.includes(key)
      if (want && !had) await assignSkillSeats(group.id, [{ seatId, level: 1 }])
      if (!want && had) await removeSkillSeat(group.id, seatId)
    }
    message.success(
      skillChecked.value.length
        ? `已更新 ${skillChecked.value.length} 个技能组`
        : '已移出全部技能组，队列来电不会再派给该坐席'
    )
    skillOpen.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    skillSaving.value = false
  }
}

/* ---------------------------- 绑定分机 ---------------------------- */
const extVisible = ref(false)
const extLoading = ref(false)
const extValue = ref('')
const extSeat = ref<Seat | null>(null)

/** 分机凭据：绑定成功或点「凭据」时展示 */
const credentialVisible = ref(false)
const credentialLoading = ref(false)
const credential = ref<ExtensionCredential | null>(null)
const credentialSeat = ref<Seat | null>(null)

function openBindExtension(record: Seat) {
  extSeat.value = record
  extValue.value = record.extension ?? ''
  resetFieldErrors()
  extVisible.value = true
}

async function submitExtension() {
  const extension = extValue.value?.trim()
  if (!extension) return failField('extension', '分机号不能为空')
  if (!extSeat.value?.id) return
  resetFieldErrors()
  extLoading.value = true
  try {
    const res = await bindSeatExtension(extSeat.value.id, extension)
    credential.value = res.data ?? null
    credentialSeat.value = extSeat.value
    message.success('已绑定分机并下发到 Asterisk')
    extVisible.value = false
    credentialVisible.value = true
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    extLoading.value = false
  }
}

async function openCredential(record: Seat) {
  if (!record.id) return
  if (!record.extension) {
    message.warning('该坐席还没有绑定分机')
    return
  }
  credentialSeat.value = record
  credentialLoading.value = true
  credentialVisible.value = true
  try {
    const res = await getSeatExtension(record.id)
    credential.value = res.data ?? null
  } catch (e) {
    credential.value = null
    message.error(getErrorMessage(e))
  } finally {
    credentialLoading.value = false
  }
}

function resetPassword() {
  const seat = credentialSeat.value
  const seatId = seat?.id
  if (!seat || seatId === undefined) return
  confirmAction({
    title: '重置分机密码',
    content: `重置后「${seat.seatNo} ${seat.name}」的旧 SIP 密码立即失效，已注册的话机会掉线，需要用新密码重新注册。`,
    okText: '重置',
    onOk: async () => {
      credentialLoading.value = true
      try {
        const res = await resetSeatExtensionPassword(seatId)
        credential.value = res.data ?? null
        message.success('密码已重置，旧密码立即失效')
      } catch (e) {
        message.error(getErrorMessage(e))
      } finally {
        credentialLoading.value = false
      }
    }
  })
}

async function copyCredential() {
  if (!credential.value) return
  const text = `分机：${credential.value.extension}\nSIP 用户名：${credential.value.username}\n密码：${credential.value.password}\n传输：${credential.value.transport ?? ''}\n上下文：${credential.value.context ?? ''}`
  try {
    await navigator.clipboard.writeText(text)
    message.success('已复制注册信息')
  } catch {
    message.warning('浏览器未授权剪贴板，请手动选中复制')
  }
}

/* ---------------------------- 状态切换 ---------------------------- */
const statusVisible = ref(false)
const statusLoading = ref(false)
const statusValue = ref<number>(0)
const statusSeat = ref<Seat | null>(null)

function openChangeStatus(record: Seat) {
  statusSeat.value = record
  statusValue.value = record.status ?? 0
  statusVisible.value = true
}

async function submitStatus() {
  if (!statusSeat.value?.id) return
  statusLoading.value = true
  try {
    const res = await changeSeatStatus(statusSeat.value.id, statusValue.value)
    if (res.data === false) {
      message.warning('状态切换未生效')
      return
    }
    message.success(
      `已将坐席 ${statusSeat.value?.seatNo ?? ''} 切换为${
        SEAT_STATUS_OPTIONS.find((item) => item.value === statusValue.value)?.label ?? '新状态'
      }`
    )
    statusVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    statusLoading.value = false
  }
}

/* ---------------------------- 强制复位 ----------------------------
 * 坐席卡在「通话中」时，改状态和签出都会被后端拒绝（BUSY 保护），兜底回收又要等满 TTL；
 * 这里给管理员一个即时出口。仅对话机状态为「通话中」的行出现，避免误用。
 */
const FORCE_RESET_OPTIONS = [
  { label: '话后处理', value: 4 },
  { label: '空闲', value: 1 },
  { label: '离线', value: 0 }
]
const forceVisible = ref(false)
const forceLoading = ref(false)
const forceSeat = ref<Seat | null>(null)
const forceValue = ref<number>(4)

function openForceReset(record: Seat) {
  forceSeat.value = record
  forceValue.value = 4
  forceVisible.value = true
}

async function submitForceReset() {
  const seat = forceSeat.value
  if (!seat?.id) return
  forceLoading.value = true
  try {
    const res = await forceResetSeat(seat.id, forceValue.value)
    if (res.data === false) {
      message.warning('强制复位未生效')
      return
    }
    // 后端按 Asterisk 通道快照对账，真有通话会返回业务错误，这里统一走 error 提示
    message.success(`已将坐席 ${seat.seatNo} 强制复位为${FORCE_RESET_OPTIONS.find((item) => item.value === forceValue.value)?.label ?? '新状态'}`)
    forceVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    forceLoading.value = false
  }
}

/* ---------------------------- 绑定系统用户 ----------------------------
 * 换绑/解绑走独立接口：编辑表单虽然也能带 userId，但它会把分机、并发等字段
 * 一起提交，管理员只想换个账号时容易被顺带改掉。
 */
const bindOpen = ref(false)
const bindLoading = ref(false)
const bindUserId = ref<number | undefined>(undefined)
const bindSeat = ref<Seat | null>(null)

function openBindUser(record: Seat) {
  bindSeat.value = record
  bindUserId.value = record.userId == null ? undefined : Number(record.userId)
  searchUsers('')
  bindOpen.value = true
}

async function submitBindUser() {
  const seat = bindSeat.value
  const seatId = seat?.id
  const userId = bindUserId.value
  if (!seatId) return
  if (!userId) {
    message.warning('请选择要绑定的系统用户')
    return
  }
  bindLoading.value = true
  try {
    await bindSeatUser(seatId, userId)
    message.success(`坐席 ${seat.seatNo} 已绑定账号 ${userLabel(userId)}`)
    bindOpen.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    bindLoading.value = false
  }
}

function confirmUnbindUser() {
  const seat = bindSeat.value
  const seatId = seat?.id
  if (!seatId) return
  confirmAction({
    title: '解除账号绑定',
    content: `确认解除「${seat.seatNo} ${seat.name}」与账号 ${userLabel(seat.userId)} 的绑定？`,
    okText: '解除',
    onOk: async () => {
      try {
        await unbindSeatUser(seatId)
        message.success(`已解除坐席 ${seat.seatNo} 的账号绑定`)
        bindOpen.value = false
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  fetchList()
  loadUserNames()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">工号</span>
            <el-input class="xf-w-130" v-model="query.seatNo" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">姓名</span>
            <el-input class="xf-w-130" v-model="query.name" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">状态</span>
            <el-select class="xf-w-120"
 v-model="query.status"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in SEAT_STATUS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-110"
 v-model="query.enabled"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            新建坐席
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column prop="seatNo" label="工号">
        </el-table-column>
        <el-table-column prop="name" label="姓名" width="140" show-overflow-tooltip>
        <template #default="{ row }">
        <div class="seat-name">{{ row.name || '—' }}</div>
        <div v-if="row.userId" class="seat-account">账号 {{ userLabel(row.userId) }}</div>
        </template>
        </el-table-column>
        <el-table-column prop="extension" label="分机">
        </el-table-column>
        <el-table-column label="坐席类型">
        <template #default="{ row }">
        {{ SEAT_TYPE_OPTIONS.find((item) => item.value === row.seatType)?.label || '人工坐席' }}
        </template>
        </el-table-column>
        <el-table-column label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status ?? 0])">
        {{ SEAT_STATUS_OPTIONS.find((item) => item.value === row.status)?.label || '离线' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column label="启用">
        <template #default="{ row }">
        <el-tag :type="xfTagType(enabledTagColor(row.enabled))">
        {{ row.enabled === false ? '停用' : '启用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>{{ signLoadingId === row.id ? '处理中…' : '更多' }}</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="sign" @click="toggleSign(row)">
        {{ isOnline(row) ? '签出' : '签入' }}
        </el-dropdown-item>
        <el-dropdown-item key="bind" @click="openBindExtension(row)">绑定分机</el-dropdown-item>
        <el-dropdown-item key="bindUser" @click="openBindUser(row)">绑定用户</el-dropdown-item>
        <el-dropdown-item key="skill" @click="openSkills(row)">技能组</el-dropdown-item>
        <el-dropdown-item v-if="row.extension" key="credential" @click="openCredential(row)">
        查看凭据
        </el-dropdown-item>
        <el-dropdown-item key="status" @click="openChangeStatus(row)">改状态</el-dropdown-item>
        <el-dropdown-item v-if="row.status === 2" key="forceReset" @click="openForceReset(row)">
        强制复位
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(true)" prop="seatNo" label="工号">
        </el-table-column>
        <el-table-column v-if="!(true)" prop="name" label="姓名" width="140" show-overflow-tooltip>
        <template #default="{ row }">
        <div class="seat-name">{{ row.name || '—' }}</div>
        <div v-if="row.userId" class="seat-account">账号 {{ userLabel(row.userId) }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(true)" prop="extension" label="分机">
        </el-table-column>
        <el-table-column v-if="!(true)" label="坐席类型">
        <template #default="{ row }">
        {{ SEAT_TYPE_OPTIONS.find((item) => item.value === row.seatType)?.label || '人工坐席' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(true)" label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status ?? 0])">
        {{ SEAT_STATUS_OPTIONS.find((item) => item.value === row.status)?.label || '离线' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(true)" label="设备注册" width="110">
        <template #default="{ row }">
        <el-tooltip v-if="!row.endpointId" content="先「绑定分机」，后端会写入 pjsip 配置并给出注册密码">
        <span class="seat-device-none">未绑定</span>
        </el-tooltip>
        <el-tag v-else-if="row.registered" :type="xfTagType('green')">已注册</el-tag>
        <el-tooltip v-else content="话机/软电话还没注册：点「查看凭据」拿分机号和密码，在话机或 MicroSIP 里配置后注册">
        <el-tag :type="xfTagType('orange')">未注册</el-tag>
        </el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="!(true)" prop="maxConcurrent" label="最大并发" width="80" align="right">
        </el-table-column>
        <el-table-column v-if="!(true)" label="启用">
        <template #default="{ row }">
        <el-tag :type="xfTagType(enabledTagColor(row.enabled))">
        {{ row.enabled === false ? '停用' : '启用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(true)" label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>{{ signLoadingId === row.id ? '处理中…' : '更多' }}</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="sign" @click="toggleSign(row)">
        {{ isOnline(row) ? '签出' : '签入' }}
        </el-dropdown-item>
        <el-dropdown-item key="bind" @click="openBindExtension(row)">绑定分机</el-dropdown-item>
        <el-dropdown-item key="bindUser" @click="openBindUser(row)">绑定用户</el-dropdown-item>
        <el-dropdown-item key="skill" @click="openSkills(row)">技能组</el-dropdown-item>
        <el-dropdown-item v-if="row.extension" key="credential" @click="openCredential(row)">
        查看凭据
        </el-dropdown-item>
        <el-dropdown-item key="status" @click="openChangeStatus(row)">改状态</el-dropdown-item>
        <el-dropdown-item v-if="row.status === 2" key="forceReset" @click="openForceReset(row)">
        强制复位
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="link" @click="openCreate">先建一个</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <el-pagination
        :current-page="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
        @change="handleTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">工号 {{ item.seatNo }} · 分机 {{ item.extension || '—' }}</div>
              </div>
              <el-space direction="vertical" align="end" :size="4">
                <el-tag :type="xfTagType(SEAT_STATUS_COLOR[item.status ?? 0])">
                  {{ SEAT_STATUS_OPTIONS.find((opt) => opt.value === item.status)?.label || '离线' }}
                </el-tag>
                <el-tag :type="xfTagType(enabledTagColor(item.enabled))">
                  {{ item.enabled === false ? '停用' : '启用' }}
                </el-tag>
              </el-space>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>类型</label>
                <span>{{ SEAT_TYPE_OPTIONS.find((opt) => opt.value === item.seatType)?.label || '人工坐席' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>并发</label>
                <span>{{ item.maxConcurrent ?? 0 }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>SIP</label>
                <span>{{ item.endpointId || '—' }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>账号</label>
                <span>{{ item.userId ? userLabel(item.userId) : '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a @click="toggleSign(item)">{{ isOnline(item) ? '签出' : '签入' }}</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="bind" @click="openBindExtension(item)">绑定分机</el-dropdown-item>
                    <el-dropdown-item key="bindUser" @click="openBindUser(item)">绑定用户</el-dropdown-item>
                    <el-dropdown-item key="skill" @click="openSkills(item)">技能组</el-dropdown-item>
                    <el-dropdown-item v-if="item.extension" key="cred" @click="openCredential(item)">查看凭据</el-dropdown-item>
                    <el-dropdown-item key="status" @click="openChangeStatus(item)">改状态</el-dropdown-item>
                    <el-dropdown-item v-if="item.status === 2" key="forceReset" @click="openForceReset(item)">
                      强制复位
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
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

    <el-dialog
 v-model="formVisible"
      :title="editingId ? '编辑坐席' : '新建坐席'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="工号"
 required
              
              :error="fieldHelp('seatNo')"
            >
              <el-input v-model="form.seatNo" placeholder="唯一，如 A001" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="姓名"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" placeholder="坐席姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="坐席类型">
              <el-select v-model="form.seatType"  >
<el-option v-for="(opt, optIdx) in SEAT_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分机号">
              <el-input v-model="form.extension" placeholder="对应 Asterisk 分机" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最大并发">
              <el-input-number class="xf-w-full" v-model="form.maxConcurrent" :min="1" :max="10" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="关联系统用户">
              <el-select
 v-model="form.userId"
 filterable
 clearable
 placeholder="选登录账号"
                
                :remote-method="searchUsers"
                @focus="searchUsers('')"
              >
<el-option v-for="(opt, optIdx) in userOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <p class="tip">关联系统用户用于工单"派给组"后的认领校验：账号绑了坐席、坐席在组里，才算组内成员；没绑账号的坐席不受校验。</p>
        <p class="tip">保存后会同步写入 Asterisk 的 ps_aors / ps_auths / ps_endpoints，分机号只能是 2-16 位数字。非默认租户会自动生成 t{租户编码}_分机号 的 SIP 账号，避免租户间分机冲突。</p>
      </el-form>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 width="480px"
 v-model="extVisible"
 title="绑定分机"
      
      
      
    >
      <p class="tip">坐席：{{ extSeat?.seatNo }} {{ extSeat?.name }}</p>
      <p class="tip">保存后会写入 Asterisk 三张 realtime 表，并把注册密码返回给你。</p>
      <el-form label-position="top">
        <el-form-item
 label="分机号"
          
          :error="fieldHelp('extension')"
        >
          <el-input v-model="extValue" placeholder="2-16 位数字，如 1001" />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="extVisible = false">取消</el-button>
          <el-button type="primary" :loading="extLoading" @click="submitExtension">保存</el-button>
        </template>
    </el-dialog>

    <el-dialog
 v-model="credentialVisible"
 title="分机注册信息"
 width="480px"
      
    >
      <div class="xf-spin-box"  v-loading="credentialLoading">
        <p class="tip">坐席：{{ credentialSeat?.seatNo }} {{ credentialSeat?.name }}</p>
        <el-descriptions v-if="credential" border :column="1" size="small">
          <el-descriptions-item label="逻辑分机号">{{ credential.extension }}</el-descriptions-item>
          <el-descriptions-item label="SIP 用户名">{{ credential.username }}</el-descriptions-item>
          <el-descriptions-item label="密码">
            <span class="credential">{{ credential.password }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="传输">{{ credential.transport || '—' }}</el-descriptions-item>
          <el-descriptions-item label="上下文">{{ credential.context || '—' }}</el-descriptions-item>
        </el-descriptions>
        <p class="tip">密码只在绑定和重置时返回，请让坐席写入话机或软电话后妥善保存。</p>
        <div class="credential__actions">
          <el-button type="primary" @click="copyCredential">复制注册信息</el-button>
          <el-button danger :loading="credentialLoading" @click="resetPassword">重置密码</el-button>
          <el-button @click="credentialVisible = false">关闭</el-button>
        </div>
      </div>
    </el-dialog>

    <el-dialog
 width="480px"
 v-model="statusVisible"
 title="切换坐席状态"
      
      
      
    >
      <p class="tip">坐席：{{ statusSeat?.seatNo }} {{ statusSeat?.name }}</p>
      <el-select class="xf-w-full" v-model="statusValue"  >
<el-option v-for="(opt, optIdx) in SEAT_STATUS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
    <template #footer>
          <el-button @click="statusVisible = false">取消</el-button>
          <el-button type="primary" :loading="statusLoading" @click="submitStatus">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 width="480px"
 v-model="forceVisible"
 title="强制复位坐席"
      
      
      
    >
      <p class="tip">仅用于坐席卡在「通话中」、实际已无通话的场景。后端会按 Asterisk 通道快照对账，仍有真实通话时会被拒绝。</p>
      <p class="tip">坐席：{{ forceSeat?.seatNo }} {{ forceSeat?.name }}</p>
      <el-form label-position="top">
        <el-form-item label="复位到">
          <el-select class="xf-w-full" v-model="forceValue"  >
<el-option v-for="(opt, optIdx) in FORCE_RESET_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="forceVisible = false">取消</el-button>
          <el-button type="primary" :loading="forceLoading" @click="submitForceReset">确认复位</el-button>
        </template>
    </el-dialog>

    <el-dialog
 width="480px"
 v-model="bindOpen"
 title="绑定系统用户"
      
      
      
    >
      <p class="tip">坐席：{{ bindSeat?.seatNo }} {{ bindSeat?.name }}</p>
      <p class="tip">绑定的账号用于监听票据申请与工单认领归属判断；换绑不会影响分机等其他配置。</p>
      <el-form label-position="top">
        <el-form-item label="系统用户">
          <el-select
 v-model="bindUserId"
 filterable
 clearable
 placeholder="选登录账号"
            
            :remote-method="searchUsers"
            @focus="searchUsers('')"
          >
<el-option v-for="(opt, optIdx) in userOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </el-form-item>
      </el-form>
      <template v-if="bindSeat?.userId">
        <p class="tip">当前绑定：{{ userLabel(bindSeat?.userId) }}</p>
        <el-button danger size="small" @click="confirmUnbindUser">解除绑定</el-button>
      </template>
    <template #footer>
          <el-button @click="bindOpen = false">取消</el-button>
          <el-button type="primary" :loading="bindLoading" @click="submitBindUser">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 width="480px"
 v-model="skillOpen"
      :title="`技能组 · ${skillSeat?.seatNo ?? ''} ${skillSeat?.name ?? ''}`"
      
      
      
    >
      <p class="tip">坐席必须至少在一个技能组里，队列来电才会派给他；不勾任何组等于只签入不接派单。</p>
      <div class="xf-spin-box"  v-loading="skillLoading">
        <div v-if="skillLoadError" class="skill-empty">
          <EmptyState description="技能组没取到，稍后重试">
            <template #action>
              <el-button type="link" @click="openSkills(skillSeat as Seat)">重新加载</el-button>
            </template>
          </EmptyState>
        </div>
        <div v-else-if="!skillGroups.length" class="skill-empty">
          <EmptyState description="还没有技能组，先去「坐席与技能 → 技能组」建一个" />
        </div>
        <el-checkbox-group v-else v-model="skillChecked" class="skill-group">
          <el-checkbox v-for="group in skillGroups" :key="group.id" :value="String(group.id)">
            {{ group.name }}
            <span class="skill-queue">{{ group.queueName ? ` · 队列 ${group.queueName}` : ' · 未生成队列' }}</span>
          </el-checkbox>
        </el-checkbox-group>
      </div>
    <template #footer>
          <el-button @click="skillOpen = false">取消</el-button>
          <el-button type="primary" :loading="skillSaving" @click="submitSkills">保存</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
/* 姓名下方一行「绑的哪个登录账号」，不加列也能看见绑定关系 */
.seat-name {
  line-height: 1.4;
}

.seat-account {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
  line-height: 1.4;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);

  &__right {
    margin-left: auto;
  }
}

.danger,
.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.skill-group {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
}

.skill-queue {
  color: var(--xf-text-3);
}

.skill-empty {
  padding: var(--xf-gap-lg) 0;
}

.tip {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}

.credential {
  font-family: 'SFMono-Regular', Consolas, monospace;
  font-size: var(--xf-font);
  font-weight: 600;
  letter-spacing: 0.5px;
}

.credential__actions {
  display: flex;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap-md);
}

/* 未绑定不是状态，不给 tag；与已注册/未注册两个状态 tag 区分 */
.seat-device-none {
  color: var(--xf-text-3);
}

</style>