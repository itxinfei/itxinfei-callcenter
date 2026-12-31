<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  changeRouteEnabled,
  pageRoutes,
  removeRoute,
  type CallRoute,
} from '@/apis/route'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import { getErrorMessage } from '@/utils/error'
import { xfTagType } from '@/consts/status'
import type { Id } from '@/apis/types'
import RouteFilterBar from './RouteFilterBar.vue'
import {
  directionLabel,
  scheduleLabel,
  targetValueLabel,
  targetTypeLabel,
  type RouteOptionSets,
  type RouteListQuery,
} from './route-shared'

const props = defineProps<RouteOptionSets>()

const emit = defineEmits<{
  (e: 'create'): void
  (e: 'edit', record: CallRoute): void
  (e: 'match'): void
}>()

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「路由号码/生效日程/优先级」，名称与目标加省略号 */
const { isMobile: isNarrowTable } = useViewport(1200)

const loading = ref(false)
/** 接口失败不当作"还没有路由" */
const loadError = ref(false)
const list = ref<CallRoute[]>([])
const total = ref(0)
const query = reactive<RouteListQuery>({
  name: '',
  routeNum: '',
  type: undefined,
  routeType: undefined,
  enabled: undefined,
  pageNum: 1,
  pageSize: 20,
})

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
}))

const hasFilter = computed(
  () =>
    Boolean(query.name.trim()) ||
    Boolean(query.routeNum.trim()) ||
    query.type !== undefined ||
    query.routeType !== undefined ||
    query.enabled !== undefined,
)

const emptyText = computed(() =>
  loadError.value
    ? '路由列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有路由，换个条件再试'
      : '还没有路由，号码进来后没规则就走不通',
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageRoutes({ ...query })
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
  query.routeNum = ''
  query.type = undefined
  query.routeType = undefined
  query.enabled = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onTableChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

async function toggle(record: CallRoute, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeRouteEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchList()
      return
    }
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemove(record: CallRoute) {
  confirmAction({
    title: '删除路由',
    okText: '删除',
    content: `确认删除「${record.name}」？该号码后续将走兜底路由。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeRoute(record.id as Id)
        message.success(`已删除路由 ${record.name}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    },
  })
}

function rowDirection(value?: number) {
  return directionLabel(value)
}

function rowTargetType(value?: number) {
  return targetTypeLabel(value)
}

function rowTargetValue(record: CallRoute) {
  return targetValueLabel(record, props)
}

function rowSchedule(id?: Id | null) {
  return scheduleLabel(id, props.schedules)
}

onMounted(fetchList)
defineExpose({ fetchList })
</script>

<template>
  <RouteFilterBar
    :is-mobile="isMobile"
    :query="query"
    @search="search"
    @reset="resetQuery"
    @open-match="emit('match')"
    @open-create="emit('create')"
  />

  <el-table
    v-if="!isMobile"
    :data="list"
    v-loading="loading"
    row-key="id"
    size="small"
  >
    <el-table-column
      v-if="isNarrowTable"
      prop="name"
      label="路由名称"
      width="150"
      show-overflow-tooltip
    >
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="方向" width="80">
      <template #default="{ row }">
        <el-tag :type="xfTagType(row.type === 2 ? 'orange' : 'blue')">{{
          rowDirection(row.type)
        }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column
      v-if="isNarrowTable"
      label="目标"
      width="160"
      show-overflow-tooltip
    >
      <template #default="{ row }">
        <span class="target-cell">
          <el-tag>{{ rowTargetType(row.routeType) }}</el-tag>
          <span class="target-cell__text" :title="rowTargetValue(row)">{{ rowTargetValue(row) }}</span>
        </span>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="启用" width="70">
      <template #default="{ row }">
        <el-switch
          :model-value="row.enabled !== false"
          active-text="启用"
          inactive-text="停用"
          size="small"
          @change="(checked: boolean) => toggle(row, checked)"
          inline-prompt
        />
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="操作" width="140">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('edit', row)">编辑</a>
          <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <el-table-column
      v-if="!isNarrowTable"
      prop="name"
      label="路由名称"
      show-overflow-tooltip
    >
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="路由号码">
      <template #default="{ row }">
        <code class="xf-code">{{ row.routeNum }}</code>
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="方向">
      <template #default="{ row }">
        <el-tag :type="xfTagType(row.type === 2 ? 'orange' : 'blue')">{{
          rowDirection(row.type)
        }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="目标" show-overflow-tooltip>
      <template #default="{ row }">
        <span class="target-cell">
          <el-tag>{{ rowTargetType(row.routeType) }}</el-tag>
          <span class="target-cell__text" :title="rowTargetValue(row)">{{ rowTargetValue(row) }}</span>
        </span>
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="生效日程">
      <template #default="{ row }">
        {{ rowSchedule(row.scheduleId) }}
      </template>
    </el-table-column>
    <el-table-column
      v-if="!isNarrowTable"
      prop="level"
      label="优先级"
      width="90"
      align="right"
    >
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="启用">
      <template #default="{ row }">
        <el-switch
          :model-value="row.enabled !== false"
          active-text="启用"
          inactive-text="停用"
          size="small"
          inline-prompt
          @change="(checked: boolean) => toggle(row, checked)"
        />
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="操作" width="150">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('edit', row)">编辑</a>
          <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState :description="emptyText">
        <template #action>
          <el-button v-if="loadError" link @click="fetchList"
            >重新加载</el-button
          >
          <el-button v-else-if="hasFilter" link @click="resetQuery"
            >清空筛选</el-button
          >
          <el-button v-else type="primary" @click="emit('create')"
            >新建路由</el-button
          >
        </template>
      </EmptyState>
    </template>
  </el-table>

  <template v-if="isMobile">
    <MobileCardList
      :items="list"
      :loading="loading"
      :empty-description="emptyText"
    >
      <template #item="{ item }">
        <div class="xf-mcard__head">
          <div>
            <div class="xf-mcard__title">{{ item.name }}</div>
            <div class="xf-mcard__sub">{{ item.routeNum }}</div>
          </div>
          <el-space :size="4" :wrap="true">
            <el-tag :type="xfTagType(item.type === 2 ? 'orange' : 'blue')">{{
              rowDirection(item.type)
            }}</el-tag>
            <el-switch
              :model-value="item.enabled !== false"
              active-text="启用"
              inactive-text="停用"
              size="small"
              inline-prompt
              @change="(checked: boolean) => toggle(item, checked)"
            />
          </el-space>
        </div>
        <div class="xf-mcard__rows">
          <div class="xf-mcard__row">
            <label>目标</label>
            <span
              >{{ rowTargetType(item.routeType) }}
              {{ rowTargetValue(item) }}</span
            >
          </div>
          <div class="xf-mcard__row">
            <label>日程</label>
            <span>{{ rowSchedule(item.scheduleId) }}</span>
          </div>
        </div>
        <div class="xf-mcard__actions">
          <a @click="emit('edit', item)">编辑</a>
          <a class="danger-link" @click="confirmRemove(item)">删除</a>
        </div>
      </template>
    </MobileCardList>
  </template>
    <ListPager
    :page-num="pagination.current"
    :page-size="pagination.pageSize"
    :total="pagination.total"
    @change="onTableChange"
  />
</template>

<style scoped lang="less">
@import './route-shared.less';
</style>
