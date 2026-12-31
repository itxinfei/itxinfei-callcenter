<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage as message } from 'element-plus'
import { Download, Filter, Refresh, Search } from '@element-plus/icons-vue'
import { getSlaReport, type SlaQueueRow, type SlaReport, type SlaSlot } from '@/apis/sla'
import { getCdrSeatWorktime, type CdrSeatWorktime } from '@/apis/cdr'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import BarMeter from '@/components/BarMeter.vue'
import SlaTrendChart from '@/components/SlaTrendChart.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出报表 */
const filtersOpen = ref(false)
/** 窄表断点：7 列合计约 600，1200 以下收掉「20s 内接通」一列 */
const { isMobile: isNarrowTable } = useViewport(1200)

const loading = ref(false)
/** 接口挂了和「库里没排队事件」要分开：前者给重试入口，后者不劝用户去打测试电话 */
const loadError = ref(false)
const report = ref<SlaReport | null>(null)
const range = ref<[string, string]>([
  dayjs().startOf('day').format('YYYY-MM-DD'),
  dayjs().endOf('day').format('YYYY-MM-DD')
])
const query = reactive({
  queueName: ''
})



/** 工时表：7 列合计约 830；1200 以下收掉「空闲」一列给占用率让位 */

/** 无排队事件时后端返回全 0，视作空数据而不是错误 */
const isEmpty = computed(
  () => !loadError.value && (!report.value || (report.value.total === 0 && (report.value.queues?.length ?? 0) === 0))
)

/** 20 秒内接通量总览字段没有，从 48 个半小时槽累加 */
const slaAnsweredTotal = computed(() => (report.value?.slots ?? []).reduce((sum, s) => sum + (s.slaAnswered || 0), 0))

/** 明细只列有进队量的半小时槽：全天 48 个空槽会把表格/卡片列表撑成一屏外的空白；趋势图仍画完整时间轴 */
const activeSlots = computed(() => (report.value?.slots ?? []).filter((s) => s.total > 0 || s.slaAnswered > 0))

/** 坐席工时：数据源是状态流水，与主报表同区间但独立加载，互不阻塞 */
const worktimeRows = ref<CdrSeatWorktime[]>([])
const worktimeLoading = ref(false)
const worktimeError = ref('')

function buildParams() {
  const params: { begin?: string; end?: string; queueName?: string } = {
    begin: range.value?.[0] ?? '',
    end: range.value?.[1] ?? ''
  }
  const queueName = query.queueName.trim()
  if (queueName) params.queueName = queueName
  return params
}

async function fetchReport() {
  loading.value = true
  loadError.value = false
  // 工时与主报表同区间，但不互相阻塞：主表挂了不影响工时看数
  void fetchWorktime()
  try {
    const res = await getSlaReport(buildParams())
    report.value = res.data ?? null
  } catch (e) {
    report.value = null
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.queueName = ''
  range.value = [dayjs().startOf('day').format('YYYY-MM-DD'), dayjs().endOf('day').format('YYYY-MM-DD')]
  fetchReport()
}

async function fetchWorktime() {
  worktimeLoading.value = true
  worktimeError.value = ''
  try {
    const params: { begin?: string; end?: string } = {
      begin: range.value?.[0] ?? '',
      end: range.value?.[1] ?? ''
    }
    const res = await getCdrSeatWorktime(params)
    worktimeRows.value = res.data ?? []
  } catch (e) {
    worktimeRows.value = []
    worktimeError.value = getErrorMessage(e)
  } finally {
    worktimeLoading.value = false
  }
}

function retryWorktime() {
  void fetchWorktime()
}

function formatSeconds(value?: number) {
  const seconds = Math.max(0, value ?? 0)
  if (seconds < 60) return `${seconds} 秒`
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes} 分 ${seconds % 60} 秒`
  return `${Math.floor(minutes / 60)} 时 ${minutes % 60} 分`
}

function rateText(value?: number) {
  return `${(value ?? 0).toFixed(2)}%`
}

/** 占比分档：颜色走语义 class，不在模板里拼 hex */
function rateTone(value?: number) {
  const rate = value ?? 0
  if (rate >= 80) return 'xf-tone-good'
  if (rate >= 50) return 'xf-tone-warn'
  return 'xf-tone-bad'
}

function slotLabel(slot: number) {
  const s = Math.max(0, Math.min(47, slot))
  const hh = String(Math.floor(s / 2)).padStart(2, '0')
  return s % 2 === 0 ? `${hh}:00–${hh}:29` : `${hh}:30–${hh}:59`
}

/** 半小时槽的接听率与服务水平：分母为 0 时按 0 计，不出 NaN；服务水平与时段表明细同口径（分母=进队） */
function slotAnswerRate(item: SlaSlot) {
  return item.total > 0 ? (item.answered / item.total) * 100 : 0
}

function slotServiceLevel(item: SlaSlot) {
  return item.total > 0 ? (item.slaAnswered / item.total) * 100 : 0
}

/** 队列维度是聚合结果，行数有限，直接在前端拼 CSV，不再多开后端接口 */
function exportReport() {
  const rows = report.value?.queues ?? []
  if (!rows.length) {
    message.warning('当前没有可导出的数据')
    return
  }
  const header = ['队列', '进队量', '接通量', '放弃量', '接听率(%)', '放弃率(%)', '平均等待(秒)', '服务水平(%)']
  const lines = [header.join(',')]
  for (const row of rows) {
    lines.push([
      `"${(row.queueName || '').replace(/"/g, '""')}"`,
      row.total ?? 0,
      row.answered ?? 0,
      row.abandoned ?? 0,
      (row.answerRate ?? 0).toFixed(2),
      (row.abandonRate ?? 0).toFixed(2),
      row.avgWaitSeconds ?? 0,
      (row.serviceLevel ?? 0).toFixed(2)
    ].join(','))
  }
  const blob = new Blob([String.fromCharCode(0xfeff) + lines.join('\r\n')], { type: 'text/csv;charset=UTF-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `服务水平报表_队列_${dayjs().format('yyyyMMddHHmm')}.csv`
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

onMounted(fetchReport)
</script>

<template>
  <div class="xf-page">
    <div class="stats-grid">
      <div class="xf-card stat-card">
        <div class="stat-card__label">进队总量</div>
        <div class="stat-card__value">{{ report?.total ?? 0 }}</div>
        <div class="stat-card__foot">接通 {{ report?.answered ?? 0 }} · 放弃 {{ report?.abandoned ?? 0 }}</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">接听率</div>
        <div class="stat-card__value">{{ rateText(report?.answerRate) }}</div>
        <div class="stat-card__foot">已接听 / 进队总量</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">放弃率</div>
        <div class="stat-card__value">{{ rateText(report?.abandonRate) }}</div>
        <div class="stat-card__foot">放弃平均等待 {{ formatSeconds(report?.avgAbandonSeconds) }}</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">服务水平（20 秒）</div>
        <div class="stat-card__value">{{ rateText(report?.serviceLevel) }}</div>
        <div class="stat-card__foot">20 秒内接通 {{ slaAnsweredTotal }} 通</div>
      </div>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">统计时间</span>
            <el-date-picker
              v-model="range"
              type="daterange"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
              class="xf-w-range"
              :clearable="false"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">队列名</span>
            <el-input
 v-model="query.queueName"
 clearable
 placeholder="留空为全部队列"
 class="xf-w-170"
            />
          </div>
        </template>
        <div class="toolbar__actions">
          <el-button type="primary" @click="fetchReport">
            <Search />
            查询
          </el-button>
          <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
            <Refresh />
            重置
          </el-button>
          <el-button @click="exportReport">
            <Download />
            {{ isMobile ? '导出' : '导出本页' }}
          </el-button>
        </div>
      </div>

      <el-alert
 type="info"
 show-icon
 title="数据来自 call_queue_event：按「一次进队」统计，同一通电话在同一队列的多次事件合并成一行；转接进多个队列时按队列分别计一行，所以进队总量是进队次数而不是通话数。服务水平指 20 秒内接通的占比。没有排队事件时以上指标均为 0。"
 class="xf-mb-md"
      />

      <EmptyState v-if="loadError" description="报表暂时取不到，稍后重试">
        <template #action>
          <el-button link @click="fetchReport">重新加载</el-button>
        </template>
      </EmptyState>

      <EmptyState
 v-else-if="isEmpty"
 description="该时间段没有排队数据，来电进入队列后会自动统计"
      />

      <div v-else class="xf-spin-box"  v-loading="loading">
        <template v-if="!isMobile">
          <div class="block-title">时段趋势</div>
          <SlaTrendChart :slots="report?.slots ?? []" class="xf-mb-md" />
          <el-table :data="activeSlots" row-key="slot" size="small" class="xf-mb-md">
            <el-table-column label="时段" width="110">
              <template #default="{ row }">{{ slotLabel((row as SlaSlot).slot) }}</template>
            </el-table-column>
            <el-table-column label="进队量" width="90" align="right">
              <template #default="{ row }">{{ (row as SlaSlot).total }}</template>
            </el-table-column>
            <el-table-column v-if="!isNarrowTable" label="接通 / 放弃" width="110" align="right">
              <template #default="{ row }">{{ (row as SlaSlot).answered }} / {{ (row as SlaSlot).abandoned }}</template>
            </el-table-column>
            <el-table-column :label="'20s 内接通'" width="110" align="right">
              <template #default="{ row }">{{ (row as SlaSlot).slaAnswered }}</template>
            </el-table-column>
            <el-table-column v-if="!isNarrowTable" label="接听率" width="90" align="right">
              <template #default="{ row }">
                <span v-if="(row as SlaSlot).total > 0" class="sla-rate" :class="rateTone(slotAnswerRate(row as SlaSlot))">
                  {{ rateText(slotAnswerRate(row as SlaSlot)) }}
                </span>
                <span v-else class="sla-empty">—</span>
              </template>
            </el-table-column>
            <el-table-column label="服务水平" width="100" align="right">
              <template #default="{ row }">
                <span v-if="(row as SlaSlot).total > 0" class="sla-rate" :class="rateTone(slotServiceLevel(row as SlaSlot))">
                  {{ rateText(slotServiceLevel(row as SlaSlot)) }}
                </span>
                <span v-else class="sla-empty">—</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="block-title">队列维度</div>
          <el-table :data="report?.queues ?? []" row-key="queueName" size="small">
            <el-table-column label="队列" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ (row as SlaQueueRow).queueName || '（未分配队列）' }}</template>
            </el-table-column>
            <el-table-column label="进队量" width="90" align="right">
              <template #default="{ row }">{{ (row as SlaQueueRow).total }}</template>
            </el-table-column>
            <el-table-column v-if="!isNarrowTable" label="接通 / 放弃" width="110" align="right">
              <template #default="{ row }">{{ (row as SlaQueueRow).answered }} / {{ (row as SlaQueueRow).abandoned }}</template>
            </el-table-column>
            <el-table-column label="接听率" width="90" align="right">
              <template #default="{ row }">
                <span v-if="(row as SlaQueueRow).total > 0" class="sla-rate" :class="rateTone((row as SlaQueueRow).answerRate)">
                  {{ rateText((row as SlaQueueRow).answerRate) }}
                </span>
                <span v-else class="sla-empty">—</span>
              </template>
            </el-table-column>
            <el-table-column v-if="!isNarrowTable" label="放弃率" width="90" align="right">
              <template #default="{ row }">
                <span v-if="(row as SlaQueueRow).total > 0">{{ rateText((row as SlaQueueRow).abandonRate) }}</span>
                <span v-else class="sla-empty">—</span>
              </template>
            </el-table-column>
            <el-table-column v-if="!isNarrowTable" label="平均等待" width="100" align="right">
              <template #default="{ row }">{{ formatSeconds((row as SlaQueueRow).avgWaitSeconds) }}</template>
            </el-table-column>
            <el-table-column label="服务水平" width="100" align="right">
              <template #default="{ row }">
                <span v-if="(row as SlaQueueRow).total > 0" class="sla-rate" :class="rateTone((row as SlaQueueRow).serviceLevel)">
                  {{ rateText((row as SlaQueueRow).serviceLevel) }}
                </span>
                <span v-else class="sla-empty">—</span>
              </template>
            </el-table-column>
          </el-table>
        </template>

        <template v-else>
          <div class="block-title">时段趋势</div>
          <SlaTrendChart :slots="report?.slots ?? []" class="xf-mb-md" />
          <MobileCardList :items="activeSlots" empty-description="该时间段没有排队数据">
            <template #item="{ item }">
              <div class="xf-mcard__head">
                <div class="xf-mcard__title">{{ slotLabel(item.slot) }}</div>
                <div class="xf-mcard__sub">进队 {{ item.total }}</div>
              </div>
              <div class="xf-mcard__rows">
                <div class="xf-mcard__row"><span>接通 / 放弃</span><b>{{ item.answered }} / {{ item.abandoned }}</b></div>
                <div class="xf-mcard__row">
                  <span>接听率</span>
                  <b :class="item.total > 0 ? rateTone(slotAnswerRate(item)) : ''">{{ item.total > 0 ? rateText(slotAnswerRate(item)) : '—' }}</b>
                </div>
                <div class="xf-mcard__row">
                  <span>服务水平</span>
                  <b :class="item.total > 0 ? rateTone(slotServiceLevel(item)) : ''">{{ item.total > 0 ? rateText(slotServiceLevel(item)) : '—' }}</b>
                </div>
              </div>
            </template>
          </MobileCardList>

          <div class="block-title">队列维度</div>
          <MobileCardList :items="report?.queues ?? []" empty-description="没有队列数据">
            <template #item="{ item }">
              <div class="xf-mcard__head">
                <div class="xf-mcard__title">{{ item.queueName || '（未分配）' }}</div>
                <div class="xf-mcard__sub" :class="rateTone(item.answerRate)">接听 {{ rateText(item.answerRate) }}</div>
              </div>
              <div class="xf-mcard__rows">
                <div class="xf-mcard__row"><span>进队量</span><b>{{ item.total }}</b></div>
                <div class="xf-mcard__row"><span>接通 / 放弃</span><b>{{ item.answered }} / {{ item.abandoned }}</b></div>
                <div class="xf-mcard__row"><span>放弃率</span><b>{{ item.total > 0 ? rateText(item.abandonRate) : '—' }}</b></div>
                <div class="xf-mcard__row"><span>平均等待</span><b>{{ formatSeconds(item.avgWaitSeconds) }}</b></div>
                <div class="xf-mcard__row"><span>服务水平</span><b>{{ item.total > 0 ? rateText(item.serviceLevel) : '—' }}</b></div>
              </div>
            </template>
          </MobileCardList>
        </template>
      </div>
    </div>

    <div class="xf-card xf-card--solid xf-mt-md">
      <div class="block-title">坐席工时</div>
      <div class="xf-spin-box"  v-loading="worktimeLoading">
        <EmptyState v-if="worktimeError" compact description="工时数据暂时取不到，请稍后重试">
          <template #action>
            <el-button link @click="retryWorktime">重新加载</el-button>
          </template>
        </EmptyState>
        <EmptyState v-else-if="!worktimeRows.length" description="该时间段没有坐席在线记录" />

        <el-table v-else-if="!isMobile" :data="worktimeRows" row-key="seatId" size="small">
<el-table-column v-if="isNarrowTable" label="占用率" width="220" align="right">
        <template #default="{ row }">
        <div class="wt-meter">
        <BarMeter
        :value="(row as CdrSeatWorktime).occupancyRate"
        :max="100"
        :tone="(row as CdrSeatWorktime).occupancyRate >= 80 ? 'success' : (row as CdrSeatWorktime).occupancyRate >= 50 ? 'primary' : 'warn'"
        />
        <span class="wt-meter__text">{{ rateText((row as CdrSeatWorktime).occupancyRate) }}</span>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="空闲" width="100" align="right">
        <template #default="{ row }">
        {{ formatSeconds((row as CdrSeatWorktime).idleSeconds) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="占用率" width="220" align="right">
        <template #default="{ row }">
        <div class="wt-meter">
        <BarMeter
        :value="(row as CdrSeatWorktime).occupancyRate"
        :max="100"
        :tone="(row as CdrSeatWorktime).occupancyRate >= 80 ? 'success' : (row as CdrSeatWorktime).occupancyRate >= 50 ? 'primary' : 'warn'"
        />
        <span class="wt-meter__text">{{ rateText((row as CdrSeatWorktime).occupancyRate) }}</span>
        </div>
        </template>
        </el-table-column>
      </el-table>

        <MobileCardList v-else :items="worktimeRows" empty-description="该时间段没有坐席在线记录">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.seatNo }} · {{ item.name }}</div>
              <div class="xf-mcard__sub">分机 {{ item.extension || '未绑定' }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>在线时长</span><b>{{ formatSeconds(item.onlineSeconds) }}</b></div>
              <div class="xf-mcard__row"><span>通话 / 示忙</span><b>{{ formatSeconds(item.talkSeconds) }} / {{ formatSeconds(item.busySeconds) }}</b></div>
              <div class="xf-mcard__row"><span>空闲时长</span><b>{{ formatSeconds(item.idleSeconds) }}</b></div>
              <div class="xf-mcard__row">
                <span>占用率</span>
                <b :class="rateTone(item.occupancyRate)">{{ rateText(item.occupancyRate) }}</b>
              </div>
            </div>
          </template>
        </MobileCardList>
      </div>
      <div class="work-foot">口径：在线 = 非离线状态累计；示忙 = 小休 + 话后处理；占用率 =（通话 + 示忙）/ 在线；整天离线的坐席不展示。</div>
    </div>
  </div>
</template>

<style scoped lang="less">
.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--xf-gap);
  }
}

.stat-card {
  padding: var(--xf-gap-md);

  &__label {
    font-size: var(--xf-font-sm);
    color: var(--xf-text-2);
  }

  &__value {
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-xl);
    font-weight: 600;
    line-height: 1.2;
    color: var(--xf-text-1);
  }

  &__foot {
    margin-top: var(--xf-gap-2xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-2);
  }
}

.block-title {
  margin-bottom: var(--xf-gap-xs);
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
}

.sla-rate {
  font-weight: 600;
}

/* 无进队的小时桶不参与分档，不给红色误报 */
.sla-empty {
  color: var(--xf-text-3);
}

/* 坐席工时 */
.wt-seat {
  font-size: var(--xf-font);
  color: var(--xf-text-1);
}

.wt-name {
  margin-top: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.wt-meter {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;

  &__text {
    flex: none;
    min-width: 64px;
    text-align: right;
    font-weight: 600;
    font-variant-numeric: tabular-nums;
  }
}

/* 手机卡片行：全局 main.less 的 span 带 min-width:0 + 省略号，flex 会先压 label，
   出现「通话 /…」截断；这里让 label 按内容占宽，长数值自然折行、不被右缘裁掉 */
.xf-mcard__row {
  > span {
    flex: none;
  }
}

.work-foot {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}
</style>
