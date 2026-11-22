<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import { PlusOutlined, ReloadOutlined, TeamOutlined } from '@ant-design/icons-vue'
import {
  assignSkillSeats,
  changeSkillGroupEnabled,
  createSkillGroup,
  listSkillSeats,
  pageSkillGroups,
  removeSkillGroup,
  removeSkillSeat,
  updateSkillGroup,
  type SeatSkill,
  type SkillGroup
} from '@/apis/skill'
import { pageSeats, type Seat } from '@/apis/seat'

const STRATEGY_OPTIONS = [
  { label: '随机', value: 0 },
  { label: '轮询', value: 1 },
  { label: '最长空闲', value: 2 },
  { label: '当天最少应答', value: 3 },
  { label: '最长话后时长', value: 4 }
]

const FULL_BUSY_OPTIONS = [
  { label: '排队', value: 0 },
  { label: '溢出', value: 1 },
  { label: '挂机', value: 2 }
]

const OVERFLOW_OPTIONS = [
  { label: '挂机', value: 0 },
  { label: '转 IVR', value: 1 }
]

const SEAT_STATUS: Record<number, string> = {
  0: '离线',
  1: '空闲',
  2: '通话中',
  3: '小休',
  4: '话后处理'
}

const seatColumns = [
  { title: '工号', dataIndex: 'seatNo', width: 110 },
  { title: '姓名', dataIndex: 'name', width: 110 },
  { title: '分机', dataIndex: 'extension', width: 100 },
  { title: '状态', key: 'status', width: 100 },
  { title: '操作', key: 'action', width: 80 }
]

const loading = ref(false)
const list = ref<SkillGroup[]>([])
const total = ref(0)

const query = reactive({
  name: '',
  queueName: '',
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const columns = [
  { title: '技能组名称', dataIndex: 'name', width: 180 },
  { title: '队列名', dataIndex: 'queueName', width: 140 },
  { title: '分配策略', key: 'strategyType', width: 130 },
  { title: '全忙处理', key: 'fullBusyType', width: 110 },
  { title: '排队超时', key: 'timeOut', width: 110 },
  { title: '最大排队', key: 'queueLength', width: 110 },
  { title: '状态', key: 'enabled', width: 90 },
  { title: '操作', key: 'action', width: 220, fixed: 'right' as const }
]

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

async function fetchList() {
  loading.value = true
  try {
    const res = await pageSkillGroups({ ...query })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
    message.error(extractMessage(e))
  } finally {
    loading.value = false
  }
}

function extractMessage(e: unknown) {
  const body = e as { message?: string; msg?: string }
  return body?.message || body?.msg || '请求失败，确认后端服务是否已启动'
}

function handleTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.queueName = ''
  query.enabled = undefined
  query.pageNum = 1
  fetchList()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<SkillGroup>({
  name: '',
  queueName: '',
  strategyType: 0,
  fullBusyType: 0,
  overflowType: 0,
  overflowValue: '',
  timeOut: 60,
  queueLength: 50,
  description: '',
  enabled: true
})

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    name: '',
    queueName: '',
    strategyType: 0,
    fullBusyType: 0,
    overflowType: 0,
    overflowValue: '',
    timeOut: 60,
    queueLength: 50,
    description: '',
    enabled: true
  })
  formVisible.value = true
}

function openEdit(record: SkillGroup) {
  editingId.value = record.id ?? null
  Object.assign(form, record)
  formVisible.value = true
}

async function submitForm() {
  if (!form.name?.trim()) {
    message.warning('技能组名称不能为空')
    return
  }
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateSkillGroup({ ...form, id: editingId.value })
    } else {
      await createSkillGroup({ ...form })
    }
    message.success(editingId.value ? '已更新' : '已新增')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(extractMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function toggleEnabled(record: SkillGroup, enabled: boolean) {
  try {
    await changeSkillGroupEnabled(record.id as number, enabled)
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(extractMessage(e))
  }
}

function confirmRemove(record: SkillGroup) {
  Modal.confirm({
    title: '删除技能组',
    content: `确认删除「${record.name}」？该组下的坐席关系会一并清理。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeSkillGroup(record.id as number)
        message.success('已删除')
        fetchList()
      } catch (e) {
        message.error(extractMessage(e))
      }
    }
  })
}

/* ---------------------------- 坐席分配 ---------------------------- */
const seatsVisible = ref(false)
const seatsLoading = ref(false)
const currentGroup = ref<SkillGroup | null>(null)
const groupSeats = ref<SeatSkill[]>([])
const seatOptions = ref<Seat[]>([])
const selectedSeatIds = ref<number[]>([])

async function openSeats(record: SkillGroup) {
  currentGroup.value = record
  seatsVisible.value = true
  selectedSeatIds.value = []
  await Promise.all([loadGroupSeats(), loadSeatOptions()])
}

async function loadGroupSeats() {
  if (!currentGroup.value?.id) return
  seatsLoading.value = true
  try {
    const res = await listSkillSeats(currentGroup.value.id)
    groupSeats.value = res.data ?? []
    selectedSeatIds.value = groupSeats.value.map((item) => item.seatId)
  } catch (e) {
    groupSeats.value = []
    message.error(extractMessage(e))
  } finally {
    seatsLoading.value = false
  }
}

async function loadSeatOptions() {
  try {
    const res = await pageSeats({ pageNum: 1, pageSize: 200, enabled: true })
    seatOptions.value = res.data?.list ?? []
  } catch (e) {
    seatOptions.value = []
  }
}

async function saveSeats() {
  if (!currentGroup.value?.id) return
  try {
    await assignSkillSeats(
      currentGroup.value.id,
      selectedSeatIds.value.map((seatId) => ({ seatId, level: 1 }))
    )
    message.success('已保存坐席分配')
    await loadGroupSeats()
  } catch (e) {
    message.error(extractMessage(e))
  }
}

async function deleteSeat(item: SeatSkill) {
  if (!currentGroup.value?.id) return
  try {
    await removeSkillSeat(currentGroup.value.id, item.seatId)
    message.success('已移出技能组')
    await loadGroupSeats()
  } catch (e) {
    message.error(extractMessage(e))
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-input v-model:value="query.name" allow-clear placeholder="技能组名称" style="width: 180px" />
        <a-input v-model:value="query.queueName" allow-clear placeholder="队列名" style="width: 160px" />
        <a-select
          v-model:value="query.enabled"
          allow-clear
          placeholder="状态"
          style="width: 120px"
          :options="[
            { label: '启用', value: true },
            { label: '停用', value: false }
          ]"
        />
        <a-button type="primary" @click="search">查询</a-button>
        <a-button @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            新建技能组
          </a-button>
        </div>
      </div>

      <a-table
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="middle"
        :scroll="{ x: 1100 }"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'strategyType'">
            {{ STRATEGY_OPTIONS.find((item) => item.value === record.strategyType)?.label || '随机' }}
          </template>
          <template v-else-if="column.key === 'fullBusyType'">
            {{ FULL_BUSY_OPTIONS.find((item) => item.value === record.fullBusyType)?.label || '排队' }}
          </template>
          <template v-else-if="column.key === 'timeOut'">
            {{ record.timeOut ? `${record.timeOut} 秒` : '—' }}
          </template>
          <template v-else-if="column.key === 'queueLength'">
            {{ record.queueLength ?? '—' }}
          </template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch
              :checked="record.enabled !== false"
              checked-children="启用"
              un-checked-children="停用"
              size="small"
              @change="(checked: boolean) => toggleEnabled(record, checked)"
            />
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a @click="openSeats(record)">
                <TeamOutlined />
                坐席
              </a>
              <a class="danger" @click="confirmRemove(record)">删除</a>
            </a-space>
          </template>
        </template>

        <template #emptyText>
          <div class="empty">
            <p>暂无技能组数据</p>
            <a-button type="link" @click="openCreate">先建一个</a-button>
          </div>
        </template>
      </a-table>
    </div>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑技能组' : '新建技能组'"
      :confirm-loading="formLoading"
      width="620px"
      ok-text="保存"
      @ok="submitForm"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="技能组名称" required>
              <a-input v-model:value="form.name" placeholder="如：售后一组" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="Asterisk 队列名">
              <a-input v-model:value="form.queueName" placeholder="留空自动生成" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="分配策略">
              <a-select v-model:value="form.strategyType" :options="STRATEGY_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="全忙处理">
              <a-select v-model:value="form.fullBusyType" :options="FULL_BUSY_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="溢出策略">
              <a-select v-model:value="form.overflowType" :options="OVERFLOW_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="溢出值">
              <a-input v-model:value="form.overflowValue" placeholder="转 IVR 时填路由编码" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="排队超时（秒）">
              <a-input-number v-model:value="form.timeOut" :min="0" :max="3600" style="width: 100%" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="最大排队人数">
              <a-input-number v-model:value="form.queueLength" :min="0" :max="1000" style="width: 100%" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="描述">
              <a-textarea v-model:value="form.description" :rows="2" placeholder="用于说明该技能组的业务范围" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>

    <a-drawer
      v-model:open="seatsVisible"
      :title="`坐席分配 · ${currentGroup?.name || ''}`"
      width="560"
    >
      <div class="seats">
        <div class="seats__hint">
          勾选即为该技能组成员；保存后按覆盖式写入，取消勾选会被移出。
        </div>
        <a-select
          v-model:value="selectedSeatIds"
          mode="multiple"
          allow-clear
          placeholder="选择坐席"
          option-filter-prop="label"
          style="width: 100%"
          :options="
            seatOptions.map((seat) => ({
              label: `${seat.seatNo} ${seat.name}${seat.extension ? ' · ' + seat.extension : ''}`,
              value: seat.id
            }))
          "
        />
        <div class="seats__actions">
          <a-button type="primary" @click="saveSeats">保存分配</a-button>
          <a-button :loading="seatsLoading" @click="loadGroupSeats">刷新</a-button>
        </div>

        <a-table
          :columns="seatColumns"
          :data-source="groupSeats"
          :loading="seatsLoading"
          :pagination="false"
          row-key="seatId"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'status'">
              {{ record.status == null ? '—' : SEAT_STATUS[record.status] || '未知' }}
            </template>
            <template v-else-if="column.key === 'action'">
              <a class="danger" @click="deleteSeat(record)">移出</a>
            </template>
          </template>
          <template #emptyText>该技能组还没有坐席</template>
        </a-table>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: 16px;

  &__right {
    margin-left: auto;
  }
}

.danger {
  color: #d4380d;
}

.empty {
  padding: 24px 0;
  color: var(--xf-text-3);

  p {
    margin-bottom: 4px;
  }
}

.seats__hint {
  margin-bottom: 12px;
  font-size: 12px;
  line-height: 1.8;
  color: var(--xf-text-3);
}

.seats__actions {
  display: flex;
  gap: var(--xf-gap);
  margin: 16px 0;
}
</style>
