<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import { PlusOutlined, ReloadOutlined } from '@ant-design/icons-vue'
import {
  bindSeatExtension,
  changeSeatStatus,
  createSeat,
  pageSeats,
  removeSeat,
  SEAT_STATUS_OPTIONS,
  SEAT_TYPE_OPTIONS,
  updateSeat,
  type Seat
} from '@/apis/seat'
import { getErrorMessage } from '@/utils/error'

const STATUS_COLOR: Record<number, string> = {
  0: 'default',
  1: 'green',
  2: 'blue',
  3: 'orange',
  4: 'purple'
}

const loading = ref(false)
const list = ref<Seat[]>([])
const total = ref(0)

const query = reactive({
  seatNo: '',
  name: '',
  status: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const columns = [
  { title: '工号', dataIndex: 'seatNo', width: 130 },
  { title: '姓名', dataIndex: 'name', width: 130 },
  { title: '分机', dataIndex: 'extension', width: 110 },
  { title: '坐席类型', key: 'seatType', width: 120 },
  { title: '状态', key: 'status', width: 110 },
  { title: '最大并发', dataIndex: 'maxConcurrent', width: 100 },
  { title: '启用', key: 'enabled', width: 90 },
  { title: '操作', key: 'action', width: 250, fixed: 'right' as const }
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
    const res = await pageSeats({ ...query })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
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

function handleTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<Seat>({
  seatNo: '',
  name: '',
  extension: '',
  seatType: 1,
  maxConcurrent: 1,
  enabled: true
})

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    seatNo: '',
    name: '',
    extension: '',
    seatType: 1,
    maxConcurrent: 1,
    enabled: true
  })
  formVisible.value = true
}

function openEdit(record: Seat) {
  editingId.value = record.id ?? null
  Object.assign(form, {
    seatNo: record.seatNo,
    name: record.name,
    extension: record.extension ?? '',
    seatType: record.seatType ?? 1,
    maxConcurrent: record.maxConcurrent ?? 1,
    enabled: record.enabled !== false
  })
  formVisible.value = true
}

async function submitForm() {
  if (!form.seatNo?.trim()) {
    message.warning('工号不能为空')
    return
  }
  if (!form.name?.trim()) {
    message.warning('姓名不能为空')
    return
  }
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateSeat({ ...form, id: editingId.value })
    } else {
      await createSeat({ ...form })
    }
    message.success(editingId.value ? '已更新' : '已新增')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: Seat) {
  Modal.confirm({
    title: '删除坐席',
    content: `确认删除「${record.seatNo} ${record.name}」？`,
    okType: 'danger',
    onOk: async () => {
      if (!record.id) return
      try {
        await removeSeat(record.id)
        message.success('已删除')
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* ---------------------------- 绑定分机 ---------------------------- */
const extVisible = ref(false)
const extLoading = ref(false)
const extValue = ref('')
const extSeat = ref<Seat | null>(null)

function openBindExtension(record: Seat) {
  extSeat.value = record
  extValue.value = record.extension ?? ''
  extVisible.value = true
}

async function submitExtension() {
  if (!extValue.value?.trim()) {
    message.warning('分机号不能为空')
    return
  }
  if (!extSeat.value?.id) return
  extLoading.value = true
  try {
    const res = await bindSeatExtension(extSeat.value.id, extValue.value.trim())
    if (res.data === false) {
      message.warning('绑定未生效，请确认分机号是否被占用')
      return
    }
    message.success('已绑定分机')
    extVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    extLoading.value = false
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
    message.success('状态已切换')
    statusVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    statusLoading.value = false
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-input v-model:value="query.seatNo" allow-clear placeholder="工号" style="width: 150px" />
        <a-input v-model:value="query.name" allow-clear placeholder="姓名" style="width: 150px" />
        <a-select
          v-model:value="query.status"
          allow-clear
          placeholder="状态"
          style="width: 130px"
          :options="SEAT_STATUS_OPTIONS"
        />
        <a-select
          v-model:value="query.enabled"
          allow-clear
          placeholder="是否启用"
          style="width: 130px"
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
            新建坐席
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
          <template v-if="column.key === 'seatType'">
            {{ SEAT_TYPE_OPTIONS.find((item) => item.value === record.seatType)?.label || '人工坐席' }}
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="STATUS_COLOR[record.status ?? 0]">
              {{ SEAT_STATUS_OPTIONS.find((item) => item.value === record.status)?.label || '离线' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'enabled'">
            {{ record.enabled === false ? '停用' : '启用' }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a @click="openBindExtension(record)">绑定分机</a>
              <a @click="openChangeStatus(record)">状态</a>
              <a class="danger" @click="confirmRemove(record)">删除</a>
            </a-space>
          </template>
        </template>

        <template #emptyText>
          <div class="empty">
            <p>暂无坐席数据</p>
            <a-button type="link" @click="openCreate">先建一个</a-button>
          </div>
        </template>
      </a-table>
    </div>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑坐席' : '新建坐席'"
      :confirm-loading="formLoading"
      width="560px"
      ok-text="保存"
      @ok="submitForm"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="工号" required>
              <a-input v-model:value="form.seatNo" placeholder="唯一，如 A001" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="姓名" required>
              <a-input v-model:value="form.name" placeholder="坐席姓名" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="坐席类型">
              <a-select v-model:value="form.seatType" :options="SEAT_TYPE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="分机号">
              <a-input v-model:value="form.extension" placeholder="对应 Asterisk 分机" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="最大并发">
              <a-input-number v-model:value="form.maxConcurrent" :min="1" :max="10" style="width: 100%" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" />
            </a-form-item>
          </a-col>
        </a-row>
        <p class="tip">分机号只写业务表，尚未同步 Asterisk 的 ps_endpoints / ps_aors。</p>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="extVisible"
      title="绑定分机"
      :confirm-loading="extLoading"
      ok-text="保存"
      @ok="submitExtension"
    >
      <p class="tip">坐席：{{ extSeat?.seatNo }} {{ extSeat?.name }}</p>
      <a-input v-model:value="extValue" placeholder="分机号，如 1001" />
    </a-modal>

    <a-modal
      v-model:open="statusVisible"
      title="切换坐席状态"
      :confirm-loading="statusLoading"
      ok-text="确定"
      @ok="submitStatus"
    >
      <p class="tip">坐席：{{ statusSeat?.seatNo }} {{ statusSeat?.name }}</p>
      <a-select v-model:value="statusValue" style="width: 100%" :options="SEAT_STATUS_OPTIONS" />
    </a-modal>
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

.tip {
  font-size: 12px;
  line-height: 1.8;
  color: var(--xf-text-3);
}
</style>
