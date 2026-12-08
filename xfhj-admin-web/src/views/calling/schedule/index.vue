<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { FilterOutlined, PlusOutlined, ReloadOutlined } from '@ant-design/icons-vue'
import dayjs, { type Dayjs } from 'dayjs'
import {
  SCHEDULE_TYPE_OPTIONS,
  WEEK_OPTIONS,
  changeScheduleEnabled,
  createSchedule,
  pageSchedules,
  removeSchedule,
  updateSchedule,
  type CallSchedule
} from '@/apis/schedule'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const loading = ref(false)
/** 接口失败不当作"还没有日程" */
const loadError = ref(false)
const list = ref<CallSchedule[]>([])
const total = ref(0)
const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「优先级/生效周期」，名称列加省略号 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出日程列表 */
const filtersOpen = ref(false)
const query = reactive({
  name: '',
  type: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '日程名称', dataIndex: 'name', width: 150, ellipsis: true },
        { title: '类型', key: 'type', width: 90 },
        { title: '生效日期', key: 'day', width: 110 },
        { title: '生效时段', key: 'time', width: 120 },
        { title: '启用', key: 'enabled', width: 70 },
        { title: '操作', key: 'action', width: 140 }
      ]
    : [
        // 桌面八列合计由 960 收到 944：1280 档内容宽 958，原值会横向溢出 2px
        { title: '日程名称', dataIndex: 'name', width: 168, ellipsis: true },
        { title: '优先级', dataIndex: 'level', width: 90, align: 'right' as const },
        { title: '类型', key: 'type', width: 90 },
        { title: '生效日期', key: 'day', width: 120 },
        { title: '生效时段', key: 'time', width: 136 },
        { title: '生效周期', key: 'cycle', width: 110 },
        { title: '启用', key: 'enabled', width: 80 },
        { title: '操作', key: 'action', width: 150 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasFilter = computed(
  () => Boolean(query.name.trim()) || query.type !== undefined || query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '日程列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有日程，换个条件再试'
      : '还没有日程，坐席按日程上下班'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageSchedules({ ...query })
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
  query.name = ''
  query.type = undefined
  query.enabled = undefined
  query.pageNum = 1
  fetchList()
}

function onTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive<CallSchedule>({
  name: '',
  level: 0,
  type: 1,
  startDay: '',
  endDay: '',
  startTime: '09:00:00',
  endTime: '18:00:00',
  workCycle: '1,2,3,4,5',
  enabled: true
})
/** 日期/时间在表单里用 Dayjs 承载，提交时统一转字符串 */
const dayRange = ref<[Dayjs, Dayjs] | undefined>(undefined)
const timeRange = ref<[Dayjs, Dayjs] | undefined>(undefined)
const cycle = ref<number[]>([1, 2, 3, 4, 5])

function parseLocalDate(value?: string): Dayjs | undefined {
  if (!value) return undefined
  const parsed = dayjs(`${value.trim()} 00:00:00`)
  return parsed.isValid() ? parsed : undefined
}

/** 后端可能返回 HH:mm 或 HH:mm:ss，不能直接用固定格式硬解析 */
function parseLocalTime(value?: string): Dayjs | undefined {
  if (!value) return undefined
  const matched = value.trim().match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?$/)
  if (!matched) return undefined
  const hour = Number(matched[1])
  const minute = Number(matched[2])
  const second = Number(matched[3] ?? 0)
  if (hour > 23 || minute > 59 || second > 59) return undefined
  return dayjs().hour(hour).minute(minute).second(second).millisecond(0)
}

function syncPickersFromForm() {
  const startDay = parseLocalDate(form.startDay)
  const endDay = parseLocalDate(form.endDay)
  dayRange.value = startDay && endDay ? [startDay, endDay] : undefined
  const startTime = parseLocalTime(form.startTime)
  const endTime = parseLocalTime(form.endTime)
  timeRange.value = startTime && endTime ? [startTime, endTime] : undefined
  cycle.value = form.workCycle ? form.workCycle.split(',').map((item) => Number(item)) : [1, 2, 3, 4, 5]
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  Object.assign(form, {
    name: '',
    level: 0,
    type: 1,
    startDay: '',
    endDay: '',
    startTime: '09:00:00',
    endTime: '18:00:00',
    workCycle: '1,2,3,4,5',
    enabled: true
  })
  syncPickersFromForm()
  formVisible.value = true
}

function openEdit(record: CallSchedule) {
  resetFieldErrors()
  editingId.value = record.id ?? null
  Object.assign(form, {
    name: record.name,
    level: record.level ?? 0,
    type: record.type ?? 1,
    startDay: record.startDay ?? '',
    endDay: record.endDay ?? '',
    startTime: record.startTime ?? '',
    endTime: record.endTime ?? '',
    workCycle: record.workCycle ?? '1,2,3,4,5',
    enabled: record.enabled !== false
  })
  syncPickersFromForm()
  formVisible.value = true
}

async function submit() {
  if (!form.name?.trim()) return failField('name', '日程名称不能为空')
  if (!cycle.value.length) return failField('cycle', '生效周期至少选一天')
  if (!timeRange.value || !timeRange.value[0].isValid() || !timeRange.value[1].isValid()) {
    return failField('timeRange', '请选择生效时段')
  }
  if (form.type === 0 && (!dayRange.value || !dayRange.value[0].isValid() || !dayRange.value[1].isValid())) {
    return failField('dayRange', '指定时间类型必须选择生效日期')
  }
  resetFieldErrors()

  form.workCycle = cycle.value.toSorted((a, b) => a - b).join(',')
  form.startDay = dayRange.value ? dayRange.value[0].format('YYYY-MM-DD') : ''
  form.endDay = dayRange.value ? dayRange.value[1].format('YYYY-MM-DD') : ''
  form.startTime = timeRange.value[0].format('HH:mm:ss')
  form.endTime = timeRange.value[1].format('HH:mm:ss')

  formLoading.value = true
  try {
    if (editingId.value) {
      await updateSchedule({ ...form, id: editingId.value })
    } else {
      await createSchedule({ ...form })
    }
    message.success('日程已保存')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const switchLoading = ref<Id | undefined>(undefined)

async function toggle(record: CallSchedule, enabled: boolean) {
  if (!record.id) return
  const id = record.id
  switchLoading.value = id
  const prev = record.enabled !== false
  record.enabled = enabled
  try {
    const res = await changeScheduleEnabled(id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchList()
      return
    }
    message.success(enabled ? '日程已启用' : '日程已停用')
  } catch (e) {
    record.enabled = prev
    message.error(getErrorMessage(e))
  } finally {
    switchLoading.value = undefined
  }
}

function confirmRemove(record: CallSchedule) {
  confirmAction({
    title: '删除日程',
    okText: '删除',
    content: `确认删除「${record.name}」？仍被路由引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeSchedule(record.id as number)
        message.success('日程已删除')
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function typeLabel(value?: number) {
  return SCHEDULE_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '相对时间'
}

function cycleLabel(value?: string) {
  if (!value) return '—'
  return value
    .split(',')
    .map((item) => WEEK_OPTIONS.find((week) => week.value === Number(item))?.label ?? item)
    .join('、')
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <FilterOutlined />
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">日程名称</span>
            <a-input class="xf-w-180" v-model:value="query.name" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">类型</span>
            <a-select class="xf-w-140"
              v-model:value="query.type"
              allow-clear
              placeholder="全部"
              :options="SCHEDULE_TYPE_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-130"
              v-model:value="query.enabled"
              allow-clear
              placeholder="全部"
              :options="[
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]"
            />
          </div>
        </template>
        <a-button type="primary" @click="search">查询</a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建日程' }}
          </a-button>
        </div>
      </div>

      <a-alert
        type="info"
        show-icon
        closable
        close-text="关闭"
        message="日程用于描述「什么时候生效」：日期区间 + 每日时段 + 周几。路由与技能组引用后，非生效时段按兜底规则处理。时段不支持跨天，跨天排班请拆成两条（如 09:00-18:00、18:00-23:59）。"
        class="xf-mb-md"
      />

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'type'">
            <a-tag>{{ typeLabel(record.type) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'day'">
            {{ record.startDay && record.endDay ? `${record.startDay} ~ ${record.endDay}` : '不限日期' }}
          </template>
          <template v-else-if="column.key === 'time'">
            {{ record.startTime || '—' }} - {{ record.endTime || '—' }}
          </template>
          <template v-else-if="column.key === 'cycle'">
            {{ cycleLabel(record.workCycle) }}
          </template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch
              :checked="record.enabled !== false"
              size="small"
              :loading="switchLoading === record.id"
              @change="(checked: boolean) => toggle(record, checked)"
            />
          </template>
          <template v-else-if="column.key === 'action'">
            <div class="action-cell">
              <a @click="openEdit(record)">编辑</a>
              <a class="danger-link" @click="confirmRemove(record)">删除</a>
            </div>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建日程</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #empty-action>
            <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
            <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
            <a-button v-else type="primary" @click="openCreate">新建日程</a-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ typeLabel(item.type) }} · {{ cycleLabel(item.workCycle) }}</div>
              </div>
              <a-switch
                :checked="item.enabled !== false"
                size="small"
                :loading="switchLoading === item.id"
                @change="(checked: boolean) => toggle(item, checked)"
              />
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>日期</label>
                <span>{{ item.startDay && item.endDay ? `${item.startDay} ~ ${item.endDay}` : '不限日期' }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>时段</label>
                <span>{{ item.startTime || '—' }} - {{ item.endTime || '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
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
      v-model:open="formVisible"
      :title="editingId ? '编辑日程' : '新建日程'"
      :confirm-loading="formLoading"
      width="640"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="日程名称"
              required
              :validate-status="fieldStatus('name')"
              :help="fieldHelp('name')"
            >
              <a-input v-model:value="form.name" placeholder="如 工作日白天" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="优先级">
              <a-input-number class="xf-w-full" v-model:value="form.level" :min="0" :max="10" :precision="0" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="类型">
              <a-select v-model:value="form.type" :options="SCHEDULE_TYPE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item
              :label="form.type === 0 ? '生效日期（必填）' : '生效日期（可空，空表示不限）'"
              :validate-status="fieldStatus('dayRange')"
              :help="fieldHelp('dayRange')"
            >
              <a-range-picker class="xf-w-full" v-model:value="dayRange" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="生效时段"
              required
              :validate-status="fieldStatus('timeRange')"
              :help="fieldHelp('timeRange')"
            >
              <a-time-range-picker class="xf-w-full"
                v-model:value="timeRange"
                format="HH:mm"

              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item
              label="生效周期"
              required
              :validate-status="fieldStatus('cycle')"
              :help="fieldHelp('cycle')"
            >
              <a-checkbox-group v-model:value="cycle" :options="WEEK_OPTIONS" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.danger-link {
  color: var(--xf-danger);
}
</style>