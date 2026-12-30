<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import dayjs from 'dayjs'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Refresh } from '@element-plus/icons-vue'
import {
  BILLING_BUDGET_STATUS,
  changeBillingStopEnabled,
  getBillingBudgetOverview,
  pageBillingDaily,
  rebuildBillingDay,
  saveBillingBudget,
  type BillingBudget,
  type BillingDaily
} from '@/apis/billing'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import ListTable from '@/components/ListTable.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { useBillingTargets } from '@/composables/useBillingTargets'
import { xfTagType } from '@/consts/status'

interface ListColumn {
  key: string
  label: string
  width?: number | string
  align?: 'left' | 'center' | 'right'
  tooltip?: boolean
}

const dailyColumns: ListColumn[] = [
  { key: 'billDate', label: '账单日期', width: 120 },
  { key: 'dimension', label: '维度', width: 90 },
  { key: 'target', label: '对象', width: 220, tooltip: true },
  { key: 'callCount', label: '通话数', width: 90, align: 'right' },
  { key: 'totalSeconds', label: '实际时长', width: 120, align: 'right' },
  { key: 'billableSeconds', label: '计费时长', width: 120, align: 'right' },
  { key: 'amountFen', label: '金额', width: 110, align: 'right' },
  { key: 'recalculatedAt', label: '最近重算', width: 170 }
]

const { isMobile } = useViewport()
const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()
const { load: loadTargets, targetLabel } = useBillingTargets()

/* ---------------------------------- 账期 ---------------------------------- */

const month = ref(dayjs().format('YYYY-MM'))
/** 重算只针对单日，默认当月第一天 */
const rebuildDate = ref(`${dayjs().format('YYYY-MM')}-01`)

watch(month, (value) => {
  rebuildDate.value = `${value}-01`
})

/* ---------------------------------- 预算 ---------------------------------- */

const overview = ref<BillingBudget | null>(null)
const overviewLoading = ref(false)
const overviewError = ref(false)
const stopLoading = ref(false)

const budgetStatusText = computed(() => {
  const status = overview.value?.status
  return (status && BILLING_BUDGET_STATUS[status as keyof typeof BILLING_BUDGET_STATUS]) || '未配置'
})

/** 后端下发旧色名，统一走 status.ts 的映射 */
const budgetStatusColor = computed(() => {
  switch (overview.value?.status) {
    case 'WARN':
      return 'orange'
    case 'STOP':
      return 'red'
    case 'OK':
      return 'green'
    default:
      return undefined
  }
})

const budgetYuan = computed(() => ((overview.value?.budgetFen ?? 0) / 100).toFixed(2))

const spentText = computed(() => {
  const spent = overview.value?.spentFen
  return spent === undefined || spent === null || spent < 0 ? '—' : `¥${(spent / 100).toFixed(2)}`
})

const usedPercent = computed(() => overview.value?.usedPercent ?? 0)

const budgetFoot = computed(() => {
  const budget = overview.value?.budgetFen ?? 0
  return budget > 0 ? `预警线 ${overview.value?.warnPercent ?? 80}%` : '还没有配置预算，先设一个'
})

const spentFoot = computed(() => {
  const spent = overview.value?.spentFen
  return spent === undefined || spent === null || spent < 0
    ? '读不到已花费，可能该月账单还没聚合'
    : '按日终账单累计'
})

const percentFoot = computed(() => {
  const budget = overview.value?.budgetFen ?? 0
  return budget > 0 ? '已花费 / 月度预算' : '无预算时按 0 处理'
})

const statusFoot = computed(() =>
  overview.value?.stopEnabled === false ? '达 100% 只提醒，不停呼' : '达 100% 按开关停呼'
)

async function fetchOverview() {
  overviewLoading.value = true
  overviewError.value = false
  try {
    const res = await getBillingBudgetOverview(month.value)
    overview.value = res.data ?? null
  } catch (e) {
    overview.value = null
    overviewError.value = true
    message.error(getErrorMessage(e))
  } finally {
    overviewLoading.value = false
  }
}

async function fetchAll() {
  await Promise.all([fetchOverview(), fetchDaily()])
}

/* -------------------------------- 预算编辑 -------------------------------- */

const budgetVisible = ref(false)
const budgetSaving = ref(false)
const budgetForm = reactive({
  month: '',
  budgetYuan: null as number | null,
  warnPercent: 80,
  stopEnabled: true
})

function openBudgetEdit() {
  resetFieldErrors()
  budgetForm.month = month.value
  budgetForm.budgetYuan = overview.value?.budgetFen != null ? Number((overview.value.budgetFen / 100).toFixed(2)) : null
  budgetForm.warnPercent = overview.value?.warnPercent ?? 80
  budgetForm.stopEnabled = overview.value?.stopEnabled !== false
  budgetVisible.value = true
}

async function submitBudget() {
  if (budgetForm.budgetYuan === null || budgetForm.budgetYuan < 0) {
    return failField('budgetYuan', '预算金额不能为负')
  }
  if (!(budgetForm.warnPercent > 0 && budgetForm.warnPercent < 100)) {
    return failField('warnPercent', '预警阈值需在 1~99 之间')
  }
  resetFieldErrors()
  budgetSaving.value = true
  try {
    await saveBillingBudget({
      month: budgetForm.month,
      // 元转分，四舍五入到整数分，避免浮点尾差
      budgetFen: Math.round(Number(budgetForm.budgetYuan) * 100),
      warnPercent: Number(budgetForm.warnPercent),
      stopEnabled: budgetForm.stopEnabled
    })
    message.success('预算已保存')
    budgetVisible.value = false
    fetchOverview()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    budgetSaving.value = false
  }
}

async function toggleStopEnabled(value: boolean) {
  stopLoading.value = true
  try {
    const res = await changeBillingStopEnabled(month.value, value)
    if (res.data === false) {
      message.warning('切换未生效，已刷新')
      await fetchOverview()
      return
    }
    if (overview.value) overview.value.stopEnabled = value
    message.success(value ? '已开启达 100% 停呼' : '已关闭达 100% 停呼')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    stopLoading.value = false
  }
}

/* --------------------------------- 日终账单 --------------------------------- */

const loading = ref(false)
const loadError = ref(false)
const list = ref<BillingDaily[]>([])
const total = ref(0)
const query = reactive({
  pageNum: 1,
  pageSize: 20
})
const rebuildLoading = ref(false)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

const dailyEmptyText = computed(() =>
  loadError.value
    ? '日终账单暂时取不到，稍后重试'
    : `${month.value} 还没有账单明细，可重算该月任意一天`
)

function formatSeconds(value?: number) {
  const seconds = Math.max(0, value ?? 0)
  if (seconds < 60) return `${seconds} 秒`
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes} 分 ${seconds % 60} 秒`
  return `${Math.floor(minutes / 60)} 时 ${minutes % 60} 分`
}

function amountText(fen?: number) {
  return `¥${((fen ?? 0) / 100).toFixed(2)}`
}

async function fetchDaily() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageBillingDaily({ month: month.value, ...query })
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

function onTableChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchDaily()
}

function confirmRebuild() {
  confirmAction({
    title: '重算单日账单',
    okText: '重算',
    content: `将删除 ${rebuildDate.value} 已算好的账单行并按当前费率重新聚合，确认继续？`,
    okType: 'primary',
    onOk: async () => {
      rebuildLoading.value = true
      try {
        const res = await rebuildBillingDay(rebuildDate.value)
        message.success(`已重算 ${rebuildDate.value}，写入 ${res.data ?? 0} 行`)
        await Promise.all([fetchDaily(), fetchOverview()])
      } catch (e) {
        message.error(getErrorMessage(e))
      } finally {
        rebuildLoading.value = false
      }
    }
  })
}

watch(month, () => {
  fetchOverview()
  fetchDaily()
})

onMounted(() => {
  void loadTargets()
  fetchAll()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">账期月份</span>
          <el-date-picker
            v-model="month"
            type="month"
            value-format="YYYY-MM"
            format="YYYY-MM"
            :clearable="false"
            :editable="false"
            class="xf-w-150"
          />
        </div>
        <div class="toolbar__right">
          <el-button @click="fetchAll">
            <Refresh />
            刷新
          </el-button>
          <el-button type="primary" @click="openBudgetEdit">编辑预算</el-button>
        </div>
      </div>

      <div v-if="overviewError" class="xf-mb-md">
        <EmptyState compact description="预算概览暂时取不到，稍后重试">
          <template #action>
            <el-button size="small" link @click="fetchOverview">重新加载</el-button>
          </template>
        </EmptyState>
      </div>

      <div v-else class="xf-spin-box" v-loading="overviewLoading">
        <div class="stats-grid">
          <div class="xf-card stat-card">
            <div class="stat-card__label">月度预算</div>
            <div class="stat-card__value">¥{{ budgetYuan }}</div>
            <div class="stat-card__foot">{{ budgetFoot }}</div>
          </div>
          <div class="xf-card stat-card">
            <div class="stat-card__label">已花费</div>
            <div class="stat-card__value">{{ spentText }}</div>
            <div class="stat-card__foot">{{ spentFoot }}</div>
          </div>
          <div class="xf-card stat-card">
            <div class="stat-card__label">占用百分比</div>
            <div class="stat-card__value">{{ usedPercent }}<span>%</span></div>
            <div class="stat-card__foot">{{ percentFoot }}</div>
          </div>
          <div class="xf-card stat-card">
            <div class="stat-card__label">当前状态</div>
            <div class="stat-card__value">
              <el-tag size="small" :type="xfTagType(budgetStatusColor)">
                {{ budgetStatusText }}
              </el-tag>
            </div>
            <div class="stat-card__foot">{{ statusFoot }}</div>
          </div>
        </div>

        <div class="budget-switch-row">
          <span class="switch-label">达 100% 自动停呼</span>
          <el-switch
            :model-value="overview?.stopEnabled !== false"
            :loading="stopLoading"
            @change="(value: boolean) => toggleStopEnabled(value)"
          />
          <span class="hint">
            预警阈值达到后账单标预警；开启停呼后，超支会拦住新的外呼任务。
          </span>
        </div>
      </div>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span class="card-title">日终账单明细</span>
        <div class="xf-field">
          <span class="xf-field__label">重算日期</span>
          <el-date-picker
            v-model="rebuildDate"
            type="date"
            value-format="YYYY-MM-DD"
            format="YYYY-MM-DD"
            :clearable="false"
            :editable="false"
            class="xf-w-160"
          />
        </div>
        <div class="toolbar__right">
          <el-button :loading="rebuildLoading" @click="confirmRebuild">重算该日账单</el-button>
        </div>
      </div>

      <ListTable
        v-if="!isMobile"
        :columns="dailyColumns"
        :data="list"
        :loading="loading"
        :row-key="(row: Record<string, unknown>) => `${row.billDate}-${row.dimension}-${row.targetId}`"
        size="small"
      >
        <template #dimension="{ row }">
          <el-tag size="small" :type="xfTagType(row.dimension === 'NUMBER' ? 'orange' : 'blue')">
            {{ row.dimension === 'NUMBER' ? '号码' : '线路' }}
          </el-tag>
        </template>
        <template #target="{ row }">{{ targetLabel(row.dimension, row.targetId) }}</template>
        <template #totalSeconds="{ row }">{{ formatSeconds(row.totalSeconds) }}</template>
        <template #billableSeconds="{ row }">{{ formatSeconds(row.billableSeconds) }}</template>
        <template #amountFen="{ row }">{{ amountText(row.amountFen) }}</template>
        <template #empty>
          <EmptyState :description="dailyEmptyText">
            <template #action>
              <el-button v-if="loadError" link @click="fetchDaily">重新加载</el-button>
              <el-button v-else link @click="confirmRebuild">重算该日</el-button>
            </template>
          </EmptyState>
        </template>
      </ListTable>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="dailyEmptyText">
          <template #empty-action>
            <el-button v-if="loadError" link @click="fetchDaily">重新加载</el-button>
            <el-button v-else link @click="confirmRebuild">重算该日</el-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.billDate || '—' }}</div>
                <div class="xf-mcard__sub">{{ targetLabel(item.dimension, item.targetId) }}</div>
              </div>
              <span class="xf-mcard__amount">{{ amountText(item.amountFen) }}</span>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>维度</span><b>{{ item.dimension === 'NUMBER' ? '号码' : '线路' }}</b></div>
              <div class="xf-mcard__row"><span>通话数</span><b>{{ item.callCount ?? 0 }}</b></div>
              <div class="xf-mcard__row"><span>实际时长</span><b>{{ formatSeconds(item.totalSeconds) }}</b></div>
              <div class="xf-mcard__row"><span>计费时长</span><b>{{ formatSeconds(item.billableSeconds) }}</b></div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <span>最近重算</span><b>{{ item.recalculatedAt || '—' }}</b>
              </div>
            </div>
          </template>
        </MobileCardList>
        <ListPager
          :page-num="pagination.current"
          :page-size="pagination.pageSize"
          :total="pagination.total"
          @change="onTableChange"
        />
      </template>
    </div>

    <el-dialog v-model="budgetVisible" title="编辑月度预算" width="520px" class="xf-modal-scroll">
      <el-form label-position="top">
        <el-form-item label="账期月份">
          <el-input :model-value="budgetForm.month" disabled />
        </el-form-item>
        <el-form-item label="预算金额（元）" required :error="fieldHelp('budgetYuan')">
          <el-input-number v-model="budgetForm.budgetYuan" :min="0" :precision="2" :step="100" class="xf-w-240" />
          <div class="form-hint">按元填写，内部以分存储；0 视为未配置预算。</div>
        </el-form-item>
        <el-form-item label="预警阈值（%）" required :error="fieldHelp('warnPercent')">
          <el-input-number v-model="budgetForm.warnPercent" :min="1" :max="99" :precision="0" :step="5" class="xf-w-240" />
          <div class="form-hint">占用达到这个百分比，账单状态标为预警。</div>
        </el-form-item>
        <el-form-item label="达 100% 停呼">
          <el-switch v-model="budgetForm.stopEnabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="budgetVisible = false">取消</el-button>
        <el-button type="primary" :loading="budgetSaving" @click="submitBudget">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="less">
.card-title {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.toolbar__right {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
}

.stat-card {
  padding: var(--xf-gap-md);
}

.stat-card__label {
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.stat-card__value {
  margin: var(--xf-gap-xs) 0 var(--xf-gap-2xs);
  min-height: var(--xf-font-xl);
  font-size: var(--xf-font-xl);
  font-weight: 600;
  line-height: 1.2;
}

.stat-card__value span {
  margin-left: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
  font-weight: 400;
  color: var(--xf-text-2);
}

.stat-card__foot {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.budget-switch-row {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  padding-top: var(--xf-gap);
  border-top: 1px dashed var(--xf-border);
}

.switch-label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
}

.hint {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.form-hint {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  line-height: 1.6;
  color: var(--xf-text-3);
}

.xf-mcard__amount {
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--xf-gap);
  }

  .budget-switch-row {
    flex-wrap: wrap;
  }
}
</style>
