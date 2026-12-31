<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  INTERCEPT_LEVEL_OPTIONS,
  INTERCEPT_RULE_OPTIONS,
  interceptLevelLabel,
  interceptRuleLabel,
  interceptSceneLabel,
  pageInterceptLogs,
  type InterceptLogRecord
} from '@/apis/interceptLog'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListTable from '@/components/ListTable.vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'

const { isMobile } = useViewport()

/* 列宽预算：固定列 864 + 原因自适应，1440 下内容区约 1168，不出内部横向滚动 */
const columns = [
  { key: 'createTime', label: '拦截时间', width: 168 },
  { key: 'phone', label: '号码', width: 120 },
  { key: 'scene', label: '场景', width: 118 },
  { key: 'rule', label: '规则', width: 132 },
  { key: 'level', label: '层级', width: 96 },
  { key: 'verdict', label: '判定', width: 90 },
  { key: 'reason', label: '原因', tooltip: true },
  { key: 'taskId', label: '任务', width: 140 }
]
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败保留上一批数据，只在顶部说明 */
const loadError = ref(false)
const list = ref<InterceptLogRecord[]>([])
const total = ref(0)

const query = reactive({
  phone: '',
  ruleType: undefined as string | undefined,
  ruleLevel: undefined as string | undefined,
  pageNum: 1,
  pageSize: 20
})
/** 时间范围单独存数组，查询时拆成 beginTime/endTime */
const timeRange = ref<[string, string] | null>(null)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

const hasFilter = computed(
  () => Boolean(query.phone.trim()) || query.ruleType !== undefined || query.ruleLevel !== undefined || Boolean(timeRange.value)
)

const emptyText = computed(() =>
  loadError.value
    ? '拦截记录暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有拦截记录，换成最近一天再看'
      : '还没有拦截记录：被守卫拦下的外呼会出现在这里'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageInterceptLogs({
      ...query,
      phone: query.phone.trim() || undefined,
      beginTime: timeRange.value?.[0],
      endTime: timeRange.value?.[1]
    })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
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
  query.phone = ''
  query.ruleType = undefined
  query.ruleLevel = undefined
  query.pageNum = 1
  query.pageSize = 20
  timeRange.value = null
  fetchList()
}

function onTableChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function formatTime(value?: string) {
  if (!value) return '—'
  return String(value).slice(0, 19)
}

/** 拦截/放行：只有 allowed 明确为 true 才算放行，其余按拦截展示 */
function isPassed(row: InterceptLogRecord) {
  return row.allowed === true
}

function ruleTagColor(ruleType?: string) {
  if (ruleType === 'BUDGET_STOP') return 'red'
  if (ruleType === 'RATE_LIMIT') return 'orange'
  if (ruleType === 'QUIET_PERIOD') return 'blue'
  return 'default'
}

onMounted(() => {
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">号码</span>
            <el-input class="xf-w-130" v-model="query.phone" clearable placeholder="模糊搜索" @keyup.enter="search" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">规则</span>
            <el-select class="xf-w-150" v-model="query.ruleType" clearable placeholder="全部">
              <el-option v-for="(opt, optIdx) in INTERCEPT_RULE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">层级</span>
            <el-select class="xf-w-100" v-model="query.ruleLevel" clearable placeholder="全部">
              <el-option v-for="(opt, optIdx) in INTERCEPT_LEVEL_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">时间</span>
            <el-date-picker
              v-model="timeRange"
              class="xf-w-range"
              type="datetimerange"
              value-format="YYYY-MM-DD HH:mm:ss"
              start-placeholder="开始"
              end-placeholder="结束"
              unlink-panels
            />
          </div>
        </template>
        <el-button v-if="!isMobile || filtersOpen" type="primary" @click="search">查询</el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">重置</el-button>
      </div>

      <div v-if="loadError && list.length" class="refresh-note">刷新失败，下面是上一次的结果</div>

      <ListTable v-if="!isMobile" :columns="columns" :data="list" :loading="loading" row-key="id" size="small">
        <template #createTime="{ row }">
          <span class="tabular">{{ formatTime(row.createTime) }}</span>
        </template>
        <template #phone="{ row }">
          <span class="tabular">{{ row.phone || '—' }}</span>
        </template>
        <template #scene="{ row }">
          {{ interceptSceneLabel(row.scene) }}
        </template>
        <template #rule="{ row }">
          <el-tag :type="xfTagType(ruleTagColor(row.ruleType))" size="small">{{ interceptRuleLabel(row.ruleType) }}</el-tag>
        </template>
        <template #level="{ row }">
          {{ interceptLevelLabel(row.ruleLevel) }}
        </template>
        <template #verdict="{ row }">
          <el-tag :type="xfTagType(isPassed(row) ? 'green' : 'red')" size="small">
            {{ isPassed(row) ? '放行' : '拦截' }}
          </el-tag>
        </template>
        <template #reason="{ row }">
          {{ row.reason || '—' }}
        </template>
        <template #taskId="{ row }">
          <span class="tabular nowrap">{{ row.taskId ?? '—' }}</span>
        </template>
        <template #empty>
          <EmptyState :description="emptyText">
            <template #action>
              <el-button v-if="loadError" link @click="fetchList">重新加载</el-button>
              <el-button v-else-if="hasFilter" link @click="resetQuery">清空筛选</el-button>
            </template>
          </EmptyState>
        </template>
      </ListTable>

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.phone || '—' }}</div>
              <div class="xf-mcard__sub">{{ formatTime(item.createTime) }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>规则</span>
                <b>{{ interceptRuleLabel(item.ruleType) }} · {{ interceptLevelLabel(item.ruleLevel) }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>场景</span>
                <b>{{ interceptSceneLabel(item.scene) }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>原因</span>
                <b>{{ item.reason || '—' }}</b>
              </div>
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
    </div>
  </div>
</template>

<style scoped lang="less">
.tabular {
  font-variant-numeric: tabular-nums;
}

.nowrap {
  white-space: nowrap;
}

.refresh-note {
  margin-bottom: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}
</style>
