<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  isCrossDay,
  pageSeatSchedules,
  removeSeatSchedule,
  type SeatScheduleRow
} from '@/apis/seatSchedule'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'

defineProps<{
  seatSelectOptions: { value: Id | undefined; label: string }[]
  shiftSelectOptions: { value: Id | undefined; label: string }[]
  isMobile: boolean
  isNarrowTable: boolean
  openCreate: () => void
  openEdit: (record: SeatScheduleRow) => void
}>()

const scheduleLoading = ref(false)
/** 接口失败不当作「还没有排班」 */
const scheduleError = ref(false)
const scheduleList = ref<SeatScheduleRow[]>([])
const scheduleTotal = ref(0)
const scheduleFiltersOpen = ref(false)
const scheduleQuery = reactive({
  workDateStart: '',
  workDateEnd: '',
  seatId: undefined as Id | undefined,
  shiftId: undefined as Id | undefined,
  pageNum: 1,
  pageSize: 20
})
const scheduleDateRange = ref<[string, string] | undefined>(undefined)

const schedulePagination = computed(() => ({
  current: scheduleQuery.pageNum,
  pageSize: scheduleQuery.pageSize,
  total: scheduleTotal.value
}))

const hasScheduleFilter = computed(
  () =>
    Boolean(scheduleQuery.workDateStart || scheduleQuery.workDateEnd) ||
    scheduleQuery.seatId !== undefined ||
    scheduleQuery.shiftId !== undefined
)

const scheduleEmptyText = computed(() =>
  scheduleError.value
    ? '排班列表暂时取不到，稍后重试'
    : hasScheduleFilter.value
      ? '这些条件下没有排班，换个条件再试'
      : '还没有排班，先在「班次管理」建班次，再回来排班'
)

async function fetchScheduleList() {
  scheduleLoading.value = true
  scheduleError.value = false
  try {
    const res = await pageSeatSchedules({ ...scheduleQuery })
    scheduleList.value = res.data?.list ?? []
    scheduleTotal.value = res.data?.total ?? 0
  } catch (e) {
    scheduleList.value = []
    scheduleTotal.value = 0
    scheduleError.value = true
    message.error(getErrorMessage(e))
  } finally {
    scheduleLoading.value = false
  }
}

function searchSchedule() {
  scheduleQuery.workDateStart = scheduleDateRange.value?.[0] ?? ''
  scheduleQuery.workDateEnd = scheduleDateRange.value?.[1] ?? ''
  scheduleQuery.pageNum = 1
  fetchScheduleList()
}

function resetScheduleQuery() {
  scheduleQuery.workDateStart = ''
  scheduleQuery.workDateEnd = ''
  scheduleQuery.seatId = undefined
  scheduleQuery.shiftId = undefined
  scheduleQuery.pageNum = 1
  scheduleQuery.pageSize = 20
  scheduleDateRange.value = undefined
  fetchScheduleList()
}

function onScheduleTableChange(current = 1, pageSize = 20){
  scheduleQuery.pageNum = current ?? 1
  scheduleQuery.pageSize = pageSize ?? 20
  fetchScheduleList()
}

function seatLabel(record: SeatScheduleRow): string {
  return record.seatName || String(record.seatId)
}

function seatSub(record: SeatScheduleRow): string {
  return [record.seatNo, record.extension].filter(Boolean).join(' · ') || '—'
}

function confirmRemove(record: SeatScheduleRow) {
  confirmAction({
    title: '删除排班',
    okText: '删除',
    content: `确认删除「${seatLabel(record)}」在 ${record.workDate} 的排班？`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeSeatSchedule(record.id as Id)
        message.success('排班已删除')
        fetchScheduleList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  fetchScheduleList()
})

defineExpose({ fetchScheduleList })
</script>

<template>
  <div class="toolbar">
    <el-button v-if="isMobile" @click="scheduleFiltersOpen = !scheduleFiltersOpen">
      <Filter />
      {{ scheduleFiltersOpen ? '收起' : '筛选' }}
    </el-button>
    <template v-if="!isMobile || scheduleFiltersOpen">
      <div class="xf-field">
        <span class="xf-field__label">日期</span>
        <el-date-picker
          type="daterange"
          class="xf-w-240"
          v-model="scheduleDateRange"
          value-format="YYYY-MM-DD"
          :clearable="true"
        />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">坐席</span>
        <el-select
          class="xf-w-180"
          v-model="scheduleQuery.seatId"
          clearable
          filterable
          placeholder="全部"
        >
          <el-option v-for="(opt, optIdx) in seatSelectOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">班次</span>
        <el-select
          class="xf-w-180"
          v-model="scheduleQuery.shiftId"
          clearable
          filterable
          placeholder="全部"
        >
          <el-option v-for="(opt, optIdx) in shiftSelectOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </div>
    </template>
    <el-button type="primary" @click="searchSchedule">查询</el-button>
    <el-button v-if="!isMobile || scheduleFiltersOpen" @click="resetScheduleQuery">
      <Refresh />
      重置
    </el-button>
    <div class="toolbar__right">
      <el-button type="primary" @click="openCreate">
        <Plus />
        {{ isMobile ? '新建' : '新建排班' }}
      </el-button>
    </div>
  </div>

  <el-alert
    type="info"
    show-icon
    closable
    close-text="关闭"
    title="同一坐席同一天只能有一条排班，重复提交会被拒绝。班次停用后不能再用于新排班，已排的班次保留展示。"
    class="xf-mb-md"
  />

  <el-table v-if="!isMobile" :data="scheduleList" v-loading="scheduleLoading" row-key="id" size="small">
    <el-table-column v-if="isNarrowTable" prop="workDate" label="排班日期" width="110">
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="坐席" width="160">
      <template #default="{ row }">
        <div class="seat-cell">
          <span class="seat-cell__name">{{ seatLabel(row) }}</span>
          <span class="seat-cell__sub">{{ seatSub(row) }}</span>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="班次" width="120" show-overflow-tooltip>
      <template #default="{ row }">
        {{ row.shiftName || '—' }}
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="时段" width="150">
      <template #default="{ row }">
        {{ row.startTime || '—' }} - {{ row.endTime || '—' }}
        <el-tag v-if="isCrossDay(row.startTime, row.endTime)" class="xf-ml-xs">
          次日
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="操作" width="100">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="openEdit(row)">编辑</a>
          <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="workDate" label="排班日期" width="118">
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="坐席" width="190">
      <template #default="{ row }">
        <div class="seat-cell">
          <span class="seat-cell__name">{{ seatLabel(row) }}</span>
          <span class="seat-cell__sub">{{ seatSub(row) }}</span>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="班次" width="140" show-overflow-tooltip>
      <template #default="{ row }">
        {{ row.shiftName || '—' }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="时段" width="160">
      <template #default="{ row }">
        {{ row.startTime || '—' }} - {{ row.endTime || '—' }}
        <el-tag v-if="isCrossDay(row.startTime, row.endTime)" class="xf-ml-xs">
          次日
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="remark" label="备注" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="操作" width="110">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="openEdit(row)">编辑</a>
          <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState :description="scheduleEmptyText">
        <template #action>
          <el-button v-if="scheduleError" type="link" @click="fetchScheduleList">
            重新加载
          </el-button>
          <el-button v-else-if="hasScheduleFilter" type="link" @click="resetScheduleQuery">
            清空筛选
          </el-button>
          <el-button v-else type="primary" @click="openCreate">新建排班</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>
  <ListPager
    :page-num="schedulePagination.current"
    :page-size="schedulePagination.pageSize"
    :total="schedulePagination.total"
    @change="onScheduleTableChange"
  />

  <template v-if="isMobile">
    <MobileCardList
      :items="scheduleList"
      :loading="scheduleLoading"
      :empty-description="scheduleEmptyText"
    >
      <template #empty-action>
        <el-button v-if="scheduleError" type="link" @click="fetchScheduleList">
          重新加载
        </el-button>
        <el-button v-else-if="hasScheduleFilter" type="link" @click="resetScheduleQuery">
          清空筛选
        </el-button>
        <el-button v-else type="primary" @click="openCreate">新建排班</el-button>
      </template>
      <template #item="{ item }">
        <div class="xf-mcard__head">
          <div>
            <div class="xf-mcard__title">{{ seatLabel(item) }}</div>
            <div class="xf-mcard__sub">
              {{ item.shiftName || '—' }} · {{ item.startTime || '—' }} -
              {{ item.endTime || '—' }}
            </div>
          </div>
          <el-tag>{{ item.workDate }}</el-tag>
        </div>
        <div class="xf-mcard__rows">
          <div class="xf-mcard__row">
            <label>工号</label>
            <span>{{ seatSub(item) }}</span>
          </div>
          <div v-if="item.remark" class="xf-mcard__row xf-mcard__row--full">
            <label>备注</label>
            <span>{{ item.remark }}</span>
          </div>
        </div>
        <div class="xf-mcard__actions">
          <a @click="openEdit(item)">编辑</a>
          <a class="danger-link" @click="confirmRemove(item)">删除</a>
        </div>
      </template>
    </MobileCardList>
  </template>
</template>

<style scoped lang="less">
@import './seat-schedule-shared.less';

/* 坐席列：姓名 + 工号/分机两行 */
.seat-cell {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);

  &__name {
    color: var(--xf-text-1);
  }

  &__sub {
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }
}
</style>
