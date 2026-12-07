<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import dayjs from 'dayjs'
import {
  CUSTOMER_LEVEL_COLORS,
  CUSTOMER_LEVEL_LABELS,
  dialCustomer,
  pageCustomer,
  removeCustomer,
  saveCustomer,
  updateCustomer,
  type Customer
} from '@/apis/customer'
import { pageSeats, type Seat } from '@/apis/seat'
import { getUser } from '@/utils/auth'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
/** 1320 以下内容区不足 1080：收掉「公司/标签/备注」，都留在编辑弹窗里；实测 1280 宽列超容器 32px */
const { isMobile: isNarrowTable } = useViewport(1320)

const operator = getUser()?.userId
const loading = ref(false)
/** 接口失败不当作"还没有客户档案" */
const loadError = ref(false)
const list = ref<Customer[]>([])
const total = ref(0)
const query = reactive({
  keyword: '',
  level: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '客户号码', dataIndex: 'maskedPhone', width: 140 },
        { title: '姓名', dataIndex: 'name', width: 110, ellipsis: true },
        { title: '等级', key: 'level', width: 80 },
        { title: '通话', key: 'calls', width: 100, align: 'right' as const },
        { title: '操作', key: 'action', width: 170 }
      ]
    : [
        { title: '客户号码', dataIndex: 'maskedPhone', width: 150 },
        { title: '姓名', dataIndex: 'name', width: 120 },
        { title: '公司', dataIndex: 'company', ellipsis: true },
        { title: '标签', key: 'tags', width: 200 },
        { title: '等级', key: 'level', width: 90 },
        { title: '备注', dataIndex: 'remark', ellipsis: true },
        { title: '通话', key: 'calls', width: 120, align: 'right' as const },
        { title: '更新时间', key: 'updateTime', width: 140 },
        { title: '操作', key: 'action', width: 170 }
      ]
)

const hasFilter = computed(() => Boolean(query.keyword.trim()) || query.level !== undefined)

function resetFilter() {
  query.keyword = ''
  query.level = undefined
  query.pageNum = 1
  load()
}

const emptyText = computed(() =>
  loadError.value
    ? '客户档案暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有客户档案，换个关键词再试'
      : '还没有客户档案，接完电话顺手记一条'
)

async function load() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageCustomer({
      keyword: query.keyword.trim() || undefined,
      level: query.level,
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

function onPageChange(page: number, size: number) {
  query.pageNum = page
  query.pageSize = size
  load()
}

/** 手机端只换页码，页长保持 20 */
function handleMobilePage(page: number) {
  onPageChange(page, query.pageSize)
}

function tagList(tags?: string) {
  if (!tags) return []
  return tags
    .split(',')
    .map((item) => item.trim())
    .filter((item) => item)
}

function formatTime(value?: string) {
  return value ? dayjs(value).format('MM-DD HH:mm') : '—'
}

/* ── 建档 / 编辑 ── */
const formVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | string | null>(null)
const form = reactive({
  phone: '',
  name: '',
  company: '',
  tags: '',
  level: 1,
  remark: ''
})

function resetForm() {
  form.phone = ''
  form.name = ''
  form.company = ''
  form.tags = ''
  form.level = 1
  form.remark = ''
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

function openEdit(row: Customer) {
  editingId.value = row.id
  resetFieldErrors()
  form.phone = ''
  form.name = row.name ?? ''
  form.company = row.company ?? ''
  form.tags = row.tags ?? ''
  form.level = row.level ?? 1
  form.remark = row.remark ?? ''
  formVisible.value = true
}

async function submitForm() {
  if (!editingId.value && !form.phone.trim()) return failField('phone', '号码不能为空')
  resetFieldErrors()
  saving.value = true
  const payload = {
    phone: form.phone.trim(),
    name: form.name.trim(),
    company: form.company.trim(),
    tags: form.tags.trim(),
    level: form.level,
    remark: form.remark.trim()
  }
  try {
    if (editingId.value) {
      await updateCustomer({ id: editingId.value, ...payload }, operator)
      message.success('客户档案已保存')
    } else {
      await saveCustomer(payload, operator)
      message.success('客户档案已创建')
    }
    formVisible.value = false
    reload()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    saving.value = false
  }
}

function confirmRemove(row: Customer) {
  confirmAction({
    title: '删除客户档案',
    content: `确定删除 ${row.maskedPhone} 的档案？删除后弹屏不再显示姓名和标签。`,
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    onOk: async () => {
      try {
        await removeCustomer(row.id)
        message.success('客户档案已删除')
        load()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* ── 回拨 ── */
const SEAT_STATUS_LABELS: Record<number, string> = {
  0: '离线',
  1: '空闲',
  2: '通话中',
  3: '小休',
  4: '话后处理'
}

const dialVisible = ref(false)
const dialing = ref(false)
const dialRow = ref<Customer | null>(null)
const dialSeatId = ref<number | string | undefined>(undefined)
const seatOptions = ref<Seat[]>([])
const seatLoading = ref(false)

/** 号码不进浏览器：只把客户 id 交给后端，由后端取全号再拨 */
async function openDial(row: Customer) {
  dialRow.value = row
  dialVisible.value = true
  dialSeatId.value = undefined
  seatLoading.value = true
  try {
    const res = await pageSeats({ pageNum: 1, pageSize: 100, enabled: true })
    seatOptions.value = res.data?.list ?? []
    // 优先落到空闲坐席，省掉每次手选
    dialSeatId.value = seatOptions.value.find((seat) => seat.status === 1)?.id
  } catch (e) {
    message.error(getErrorMessage(e))
    seatOptions.value = []
  } finally {
    seatLoading.value = false
  }
}

async function submitDial() {
  if (!dialRow.value) return
  if (dialSeatId.value === undefined || dialSeatId.value === null) {
    return failField('seatId', '请先选择坐席')
  }
  resetFieldErrors()
  dialing.value = true
  try {
    await dialCustomer(dialRow.value.id, dialSeatId.value)
    message.success('已呼起坐席话机，接听后自动拨客户')
    dialVisible.value = false
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    dialing.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="customer-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-space wrap>
          <a-input
            v-model:value="query.keyword"
            class="xf-w-240"
            placeholder="姓名 / 公司 / 号码片段 / 标签"
            allow-clear
            @press-enter="reload"
          />
          <a-select v-model:value="query.level" class="xf-w-130" placeholder="全部等级" allow-clear>
            <a-select-option :value="1">普通</a-select-option>
            <a-select-option :value="2">重点</a-select-option>
            <a-select-option :value="3">VIP</a-select-option>
          </a-select>
          <a-button type="primary" @click="reload">查询</a-button>
          <a-button type="primary" ghost @click="openCreate">新建档案</a-button>
        </a-space>
      </div>

      <a-table
        v-if="!isMobile"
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
          <template v-if="column.key === 'tags'">
            <a-space v-if="tagList(record.tags).length" wrap size="small">
              <a-tag v-for="tag in tagList(record.tags)" :key="tag">{{ tag }}</a-tag>
            </a-space>
            <span v-else class="muted">—</span>
          </template>
          <template v-else-if="column.key === 'level'">
            <a-tag :color="CUSTOMER_LEVEL_COLORS[record.level ?? 1]">
              {{ CUSTOMER_LEVEL_LABELS[record.level ?? 1] }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'calls'">
            <span>{{ record.totalCalls ?? 0 }} 次</span>
            <span class="muted"> · 接 {{ record.connectedCalls ?? 0 }}</span>
          </template>
          <template v-else-if="column.key === 'updateTime'">
            <span class="muted">{{ formatTime(record.updateTime) }}</span>
          </template>
          <template v-else-if="column.key === 'action'">
            <div class="action-cell">
              <a-button type="link" size="small" @click="openDial(record)">回拨</a-button>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="edit" @click="openEdit(record)">编辑</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
              <a class="danger-link" @click="confirmRemove(record)">删除</a>
            </div>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="load">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetFilter">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建档案</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #empty-action>
            <a-button v-if="loadError" type="link" @click="load">重新加载</a-button>
            <a-button v-else-if="hasFilter" type="link" @click="resetFilter">清空筛选</a-button>
            <a-button v-else type="primary" @click="openCreate">新建档案</a-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.maskedPhone || '—' }}</div>
                <div class="xf-mcard__sub">{{ item.name || '未填姓名' }}{{ item.company ? ` · ${item.company}` : '' }}</div>
              </div>
              <a-tag :color="CUSTOMER_LEVEL_COLORS[item.level ?? 1]">
                {{ CUSTOMER_LEVEL_LABELS[item.level ?? 1] }}
              </a-tag>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>标签</label>
                <span>{{ tagList(item.tags).join(' / ') || '—' }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>备注</label>
                <span>{{ item.remark || '—' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>更新时间</label>
                <span>{{ formatTime(item.updateTime) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>通话</label>
                <span>{{ item.totalCalls ?? 0 }} 次 · 接通 {{ item.connectedCalls ?? 0 }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openDial(item)">回拨</a>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="edit" @click="openEdit(item)">编辑</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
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

    <a-modal
      v-model:open="dialVisible"
      title="回拨客户"
      width="480"
      ok-text="呼叫"
      :confirm-loading="dialing"
      @ok="submitDial"
    >
      <a-form layout="vertical">
        <a-form-item label="客户">
          <span class="muted">
            {{ dialRow?.maskedPhone || '—' }}{{ dialRow?.name ? ` · ${dialRow.name}` : '' }}
          </span>
        </a-form-item>
        <a-form-item label="用哪个坐席的话机拨" required :validate-status="fieldStatus('seatId')" :help="fieldHelp('seatId')">
          <a-select
            v-model:value="dialSeatId"
            :loading="seatLoading"
            placeholder="先选坐席，优先空闲"
            show-search
            option-filter-prop="label"
          >
            <a-select-option
              v-for="seat in seatOptions"
              :key="seat.id"
              :value="seat.id"
              :label="`${seat.seatNo} ${seat.name}`"
            >
              {{ seat.seatNo }} · {{ seat.name }}（{{ SEAT_STATUS_LABELS[seat.status ?? 0] }}）
            </a-select-option>
          </a-select>
        </a-form-item>
        <div class="muted">坐席话机接听后自动拨客户，全程号码不出服务端。</div>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑档案' : '新建档案'"
      width="640"
      :confirm-loading="saving"
      @ok="submitForm"
    >
      <a-form layout="vertical">
        <a-form-item :label="editingId ? '号码（留空表示不改）' : '号码'" :required="!editingId" :validate-status="fieldStatus('phone')" :help="fieldHelp('phone')">
          <a-input v-model:value="form.phone" placeholder="客户完整号码，档案里存全号，页面只显示脱敏值" />
        </a-form-item>
        <a-form-item label="姓名">
          <a-input v-model:value="form.name" placeholder="可留空" />
        </a-form-item>
        <a-form-item label="公司">
          <a-input v-model:value="form.company" placeholder="可留空" />
        </a-form-item>
        <a-form-item label="标签">
          <a-input v-model:value="form.tags" placeholder="逗号分隔，例如：老客户,售后,催发票" />
        </a-form-item>
        <a-form-item label="等级">
          <a-radio-group v-model:value="form.level">
            <a-radio :value="1">普通</a-radio>
            <a-radio :value="2">重点</a-radio>
            <a-radio :value="3">VIP</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="备注">
          <a-textarea v-model:value="form.remark" :rows="3" placeholder="上次聊了什么、有什么忌讳" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.customer-page {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.muted {
  color: var(--xf-text-3);
}

.danger-link {
  color: var(--xf-danger);
}
</style>
