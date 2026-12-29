<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import {
  isCrossDay,
  pageShifts,
  type CallShift
} from '@/apis/seatSchedule'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'

defineProps<{
  isMobile: boolean
  isNarrowTable: boolean
  switchLoading: Id | undefined
  toggleShift: (record: CallShift, enabled: boolean) => void
  confirmRemoveShift: (record: CallShift) => void
  openShiftCreate: () => void
  openShiftEdit: (record: CallShift) => void
}>()

const shiftLoading = ref(false)
const shiftError = ref(false)
const shiftList = ref<CallShift[]>([])
const shiftTotal = ref(0)
const shiftFiltersOpen = ref(false)
const shiftQuery = reactive({
  name: '',
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const shiftPagination = computed(() => ({
  current: shiftQuery.pageNum,
  pageSize: shiftQuery.pageSize,
  total: shiftTotal.value
}))

const hasShiftFilter = computed(
  () => Boolean(shiftQuery.name.trim()) || shiftQuery.enabled !== undefined
)

const shiftEmptyText = computed(() =>
  shiftError.value
    ? '班次列表暂时取不到，稍后重试'
    : hasShiftFilter.value
      ? '这些条件下没有班次，换个条件再试'
      : '还没有班次，先建一个班次模板再排班'
)

async function fetchShiftList() {
  shiftLoading.value = true
  shiftError.value = false
  try {
    const res = await pageShifts({ ...shiftQuery })
    shiftList.value = res.data?.list ?? []
    shiftTotal.value = res.data?.total ?? 0
  } catch (e) {
    shiftList.value = []
    shiftTotal.value = 0
    shiftError.value = true
    message.error(getErrorMessage(e))
  } finally {
    shiftLoading.value = false
  }
}

function searchShifts() {
  shiftQuery.pageNum = 1
  fetchShiftList()
}

function resetShiftQuery() {
  shiftQuery.name = ''
  shiftQuery.enabled = undefined
  shiftQuery.pageNum = 1
  shiftQuery.pageSize = 20
  fetchShiftList()
}

function onShiftTableChange(current = 1, pageSize = 20){
  shiftQuery.pageNum = current ?? 1
  shiftQuery.pageSize = pageSize ?? 20
  fetchShiftList()
}

function shiftTimeText(record: CallShift): string {
  return `${record.startTime || '—'} - ${record.endTime || '—'}${
    isCrossDay(record.startTime, record.endTime) ? '（次日）' : ''
  }`
}

defineExpose({ fetchShiftList })
</script>

<template>
  <div class="toolbar">
    <el-button v-if="isMobile" @click="shiftFiltersOpen = !shiftFiltersOpen">
      <Filter />
      {{ shiftFiltersOpen ? '收起' : '筛选' }}
    </el-button>
    <template v-if="!isMobile || shiftFiltersOpen">
      <div class="xf-field">
        <span class="xf-field__label">班次名称</span>
        <el-input
          class="xf-w-180"
          v-model="shiftQuery.name"
          clearable
          placeholder="全部"
        />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">启用</span>
        <el-select
          class="xf-w-130"
          v-model="shiftQuery.enabled"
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
    <el-button type="primary" @click="searchShifts">查询</el-button>
    <el-button v-if="!isMobile || shiftFiltersOpen" @click="resetShiftQuery">
      <Refresh />
      重置
    </el-button>
    <div class="toolbar__right">
      <el-button type="primary" @click="openShiftCreate">
        <Plus />
        {{ isMobile ? '新建' : '新建班次' }}
      </el-button>
    </div>
  </div>

  <el-table v-if="!isMobile" :data="shiftList" v-loading="shiftLoading" row-key="id" size="small">
    <el-table-column v-if="isNarrowTable" prop="name" label="班次名称" width="140" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="时段" width="170">
      <template #default="{ row }">
        {{ shiftTimeText(row) }}
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="启用" width="70">
      <template #default="{ row }">
        <el-switch
          :model-value="row.enabled !== false"
          size="small"
          :loading="switchLoading === row.id"
          @change="(checked: boolean) => toggleShift(row, checked)"
        />
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="操作" width="110">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="openShiftEdit(row)">编辑</a>
          <a class="danger-link" @click="confirmRemoveShift(row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="name" label="班次名称" width="160" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="时段" width="190">
      <template #default="{ row }">
        {{ shiftTimeText(row) }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="remark" label="备注" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="启用" width="80">
      <template #default="{ row }">
        <el-switch
          :model-value="row.enabled !== false"
          size="small"
          :loading="switchLoading === row.id"
          @change="(checked: boolean) => toggleShift(row, checked)"
        />
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="操作" width="120">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="openShiftEdit(row)">编辑</a>
          <a class="danger-link" @click="confirmRemoveShift(row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState :description="shiftEmptyText">
        <template #action>
          <el-button v-if="shiftError" type="link" @click="fetchShiftList">
            重新加载
          </el-button>
          <el-button v-else-if="hasShiftFilter" type="link" @click="resetShiftQuery">
            清空筛选
          </el-button>
          <el-button v-else type="primary" @click="openShiftCreate">新建班次</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>
  <ListPager
    :page-num="shiftPagination.current"
    :page-size="shiftPagination.pageSize"
    :total="shiftPagination.total"
    @change="onShiftTableChange"
  />

  <template v-if="isMobile">
    <MobileCardList
      :items="shiftList"
      :loading="shiftLoading"
      :empty-description="shiftEmptyText"
    >
      <template #empty-action>
        <el-button v-if="shiftError" type="link" @click="fetchShiftList">
          重新加载
        </el-button>
        <el-button v-else-if="hasShiftFilter" type="link" @click="resetShiftQuery">
          清空筛选
        </el-button>
        <el-button v-else type="primary" @click="openShiftCreate">新建班次</el-button>
      </template>
      <template #item="{ item }">
        <div class="xf-mcard__head">
          <div>
            <div class="xf-mcard__title">{{ item.name }}</div>
            <div class="xf-mcard__sub">{{ shiftTimeText(item) }}</div>
          </div>
          <el-switch
            :model-value="item.enabled !== false"
            size="small"
            :loading="switchLoading === item.id"
            @change="(checked: boolean) => toggleShift(item, checked)"
          />
        </div>
        <div v-if="item.remark" class="xf-mcard__rows">
          <div class="xf-mcard__row xf-mcard__row--full">
            <label>备注</label>
            <span>{{ item.remark }}</span>
          </div>
        </div>
        <div class="xf-mcard__actions">
          <a @click="openShiftEdit(item)">编辑</a>
          <a class="danger-link" @click="confirmRemoveShift(item)">删除</a>
        </div>
      </template>
    </MobileCardList>
  </template>
</template>

<style scoped lang="less">
@import './seat-schedule-shared.less';
</style>
