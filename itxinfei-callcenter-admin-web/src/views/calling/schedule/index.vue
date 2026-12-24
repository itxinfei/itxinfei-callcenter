<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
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


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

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

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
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
/** 日期/时间在表单里用字符串承载（Element Plus value-format 口径），提交时直接用 */
const dayRange = ref<[string, string] | undefined>(undefined)
const timeRange = ref<[string, string] | undefined>(undefined)
const cycle = ref<number[]>([1, 2, 3, 4, 5])

function parseLocalDate(value?: string): string | undefined {
  if (!value) return undefined
  const text = value.trim().slice(0, 10)
  return dayjs(`${text} 00:00:00`).isValid() ? text : undefined
}

/** 后端可能返回 HH:mm 或 HH:mm:ss，统一成组件认的 HH:mm:ss */
function parseLocalTime(value?: string): string | undefined {
  if (!value) return undefined
  const matched = value.trim().match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?$/)
  if (!matched) return undefined
  const hour = Number(matched[1])
  const minute = Number(matched[2])
  const second = Number(matched[3] ?? 0)
  if (hour > 23 || minute > 59 || second > 59) return undefined
  return `${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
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
  if (!timeRange.value || !timeRange.value[0] || !timeRange.value[1]) {
    return failField('timeRange', '请选择生效时段')
  }
  if (form.type === 0 && (!dayRange.value || !dayRange.value[0] || !dayRange.value[1])) {
    return failField('dayRange', '指定时间类型必须选择生效日期')
  }
  resetFieldErrors()

  form.workCycle = cycle.value.toSorted((a, b) => a - b).join(',')
  form.startDay = dayRange.value ? dayRange.value[0] : ''
  form.endDay = dayRange.value ? dayRange.value[1] : ''
  form.startTime = timeRange.value[0]
  form.endTime = timeRange.value[1]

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
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">日程名称</span>
            <el-input class="xf-w-180" v-model="query.name" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">类型</span>
            <el-select class="xf-w-140"
 v-model="query.type"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in SCHEDULE_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-130"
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
            {{ isMobile ? '新建' : '新建日程' }}
          </el-button>
        </div>
      </div>

      <el-alert
 type="info"
 show-icon
 closable
 close-text="关闭"
 title="日程用于描述「什么时候生效」：日期区间 + 每日时段 + 周几。路由与技能组引用后，非生效时段按兜底规则处理。时段不支持跨天，跨天排班请拆成两条（如 09:00-18:00、18:00-23:59）。"
 class="xf-mb-md"
      />

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="日程名称" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="类型" width="90">
        <template #default="{ row }">
        <el-tag>{{ typeLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="生效日期" width="110">
        <template #default="{ row }">
        {{ row.startDay && row.endDay ? `${row.startDay} ~ ${row.endDay}` : '不限日期' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="生效时段" width="120">
        <template #default="{ row }">
        {{ row.startTime || '—' }} - {{ row.endTime || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="70">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 size="small"
        :loading="switchLoading === row.id"
        @change="(checked: boolean) => toggle(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="140">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="日程名称" width="168" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="level" label="优先级" width="90" align="right">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="类型" width="90">
        <template #default="{ row }">
        <el-tag>{{ typeLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="生效日期" width="120">
        <template #default="{ row }">
        {{ row.startDay && row.endDay ? `${row.startDay} ~ ${row.endDay}` : '不限日期' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="生效时段" width="136">
        <template #default="{ row }">
        {{ row.startTime || '—' }} - {{ row.endTime || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="生效周期" width="110">
        <template #default="{ row }">
        {{ cycleLabel(row.workCycle) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用" width="80">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 size="small"
        :loading="switchLoading === row.id"
        @change="(checked: boolean) => toggle(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建日程</el-button>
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
        @change="onTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #empty-action>
            <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
            <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
            <el-button v-else type="primary" @click="openCreate">新建日程</el-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ typeLabel(item.type) }} · {{ cycleLabel(item.workCycle) }}</div>
              </div>
              <el-switch
                :model-value="item.enabled !== false"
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

    <el-dialog
 v-model="formVisible"
      :title="editingId ? '编辑日程' : '新建日程'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="日程名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" placeholder="如 工作日白天" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="优先级">
              <el-input-number class="xf-w-full" v-model="form.level" :min="0" :max="10" :precision="0" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="类型">
              <el-select v-model="form.type"  >
<el-option v-for="(opt, optIdx) in SCHEDULE_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item
              :label="form.type === 0 ? '生效日期（必填）' : '生效日期（可空，空表示不限）'"
              
              :error="fieldHelp('dayRange')"
            >
              <el-date-picker
                type="daterange"
                class="xf-w-full"
                v-model="dayRange"
                value-format="YYYY-MM-DD"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="生效时段"
 required
              
              :error="fieldHelp('timeRange')"
            >
              <el-time-picker
                is-range
                class="xf-w-full"
                v-model="timeRange"
                format="HH:mm"
                value-format="HH:mm:ss"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item
 label="生效周期"
 required
              
              :error="fieldHelp('cycle')"
            >
              <el-checkbox-group v-model="cycle"  >
<el-checkbox v-for="(opt, optIdx) in WEEK_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-checkbox>
</el-checkbox-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-dialog>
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