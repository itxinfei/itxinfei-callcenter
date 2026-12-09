<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import dayjs, { type Dayjs } from 'dayjs'
import { message } from 'ant-design-vue'
import { ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import { getCdrSeatWorktime, type CdrSeatWorktime } from '@/apis/cdr'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import BarMeter from '@/components/BarMeter.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
/** 窄表断点：与工时列宽预算一致，1200 以下收掉「空闲」一列给占用率让位 */
const { isMobile: isNarrowTable } = useViewport(1200)

const loading = ref(false)
/** 接口挂了和「当天没人在线」要分开：前者给重试入口，后者不误导 */
const loadError = ref('')
const rows = ref<CdrSeatWorktime[]>([])
const range = ref<[Dayjs, Dayjs]>([dayjs().startOf('day'), dayjs().endOf('day')])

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
const RATE_GOOD = 80
const RATE_WARN = 50

function rateTone(value?: number) {
  const rate = value ?? 0
  if (rate >= RATE_GOOD) return 'xf-tone-good'
  if (rate >= RATE_WARN) return 'xf-tone-warn'
  return 'xf-tone-bad'
}

function meterTone(value?: number) {
  const rate = value ?? 0
  if (rate >= RATE_GOOD) return 'success'
  if (rate >= RATE_WARN) return 'primary'
  return 'warn'
}

// 有排班但整段没上线：补出来的缺勤行，页面上单独标出来
function isAbsent(row: CdrSeatWorktime) {
  return row.planSeconds > 0 && row.onlineSeconds === 0
}

/** 带符号时长：正数前缀 +，负数前缀 -（formatSeconds 只接受非负） */
function formatSigned(value?: number) {
  const seconds = value ?? 0
  const sign = seconds > 0 ? '+' : seconds < 0 ? '-' : ''
  return sign + formatSeconds(Math.abs(seconds))
}

/** 偏差配色：多在线绿、不足红、持平不染色 */
function diffTone(value?: number) {
  if (!value) return ''
  return value > 0 ? 'xf-tone-good' : 'xf-tone-bad'
}

/** 总览由当前结果集前端聚合，避免再开一个后端接口 */
const onlineSeats = computed(() => rows.value.length)
const totalOnline = computed(() => rows.value.reduce((sum, row) => sum + row.onlineSeconds, 0))
const totalTalk = computed(() => rows.value.reduce((sum, row) => sum + row.talkSeconds, 0))
const totalPlan = computed(() => rows.value.reduce((sum, row) => sum + row.planSeconds, 0))
const totalDiff = computed(() => totalOnline.value - totalPlan.value)
const avgOccupancy = computed(() => {
  if (!rows.value.length) return 0
  const online = rows.value.reduce((sum, row) => sum + row.onlineSeconds, 0)
  if (!online) return 0
  const engaged = rows.value.reduce((sum, row) => sum + row.talkSeconds + row.busySeconds, 0)
  return Math.round((engaged / online) * 10000) / 100
})

/**
 * 工时表：宽档 9 列合计约 970，窄档（<1200）收掉「空闲」「偏差」，保留计划列。
 * 宽度是各列硬下限，总和必须小于 1280 视口下的内容区宽。
 */
const columns = computed(() => {
  const base = [
    { title: '坐席', key: 'seat', width: 140 },
    { title: '分机', dataIndex: 'extension', width: 80 },
    { title: '在线', key: 'onlineSeconds', width: 90, align: 'right' as const },
    { title: '通话', key: 'talkSeconds', width: 90, align: 'right' as const },
    { title: '示忙', key: 'busySeconds', width: 90, align: 'right' as const },
    { title: '计划', key: 'planSeconds', width: 90, align: 'right' as const }
  ]
  if (isNarrowTable.value) return [...base, { title: '占用率', key: 'occupancyRate', width: 200 }]
  return [
    ...base,
    { title: '空闲', key: 'idleSeconds', width: 90, align: 'right' as const },
    { title: '偏差', key: 'diffSeconds', width: 100, align: 'right' as const },
    { title: '占用率', key: 'occupancyRate', width: 200 }
  ]
})

async function fetchWorktime() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await getCdrSeatWorktime({
      begin: range.value?.[0]?.format('YYYY-MM-DD'),
      end: range.value?.[1]?.format('YYYY-MM-DD')
    })
    rows.value = res.data ?? []
  } catch (e) {
    rows.value = []
    loadError.value = getErrorMessage(e)
    message.error(loadError.value)
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  range.value = [dayjs().startOf('day'), dayjs().endOf('day')]
  fetchWorktime()
}

onMounted(fetchWorktime)
</script>

<template>
  <div class="xf-page">
    <!-- §11：二级页不再有页内大标题，页面名由面包屑承担 -->
    <div class="xf-page__desc">按坐席状态流水聚合在线、通话、示忙与占用率，用于排班与工作量复盘。</div>

    <div class="stats-grid">
      <div class="xf-card stat-card">
        <div class="stat-card__label">在线坐席</div>
        <div class="stat-card__value">{{ onlineSeats }}</div>
        <div class="stat-card__foot">统计区间内上过线的人数</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">合计在线</div>
        <div class="stat-card__value">{{ formatSeconds(totalOnline) }}</div>
        <div class="stat-card__foot">离线段不计入</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">合计通话</div>
        <div class="stat-card__value">{{ formatSeconds(totalTalk) }}</div>
        <div class="stat-card__foot">含 AI 转人工前的接通</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">平均占用率</div>
        <div class="stat-card__value">{{ rateText(avgOccupancy) }}</div>
        <div class="stat-card__foot">（通话 + 示忙）/ 在线</div>
      </div>
      <div class="xf-card stat-card">
        <div class="stat-card__label">计划合计</div>
        <div class="stat-card__value">{{ formatSeconds(totalPlan) }}</div>
        <div class="stat-card__foot">偏差 {{ formatSigned(totalDiff) }}</div>
      </div>
    </div>

    <div class="xf-card xf-card--solid xf-mt-md">
      <div class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">统计时间</span>
          <a-range-picker
            v-model:value="range"
            format="YYYY-MM-DD"
            class="xf-w-range"
            :allow-clear="false"
          />
        </div>
        <div class="toolbar__actions">
          <a-button type="primary" @click="fetchWorktime">
            <SearchOutlined />
            查询
          </a-button>
          <a-button @click="resetQuery">
            <ReloadOutlined />
            重置
          </a-button>
        </div>
      </div>

      <a-alert
        type="info"
        show-icon
        message="实际数据来自坐席状态流水 call_seat_state_log；计划来自排班（班次时段按统计区间裁剪），偏差 = 在线 - 计划。有排班但整段没上线的坐席会作为缺勤行列出，整天没排班也没上线的坐席不出现。"
        class="xf-mb-md"
      />

      <EmptyState v-if="loadError && !loading" compact description="工时数据暂时取不到，请稍后重试">
        <template #action>
          <a-button type="link" @click="fetchWorktime">重新加载</a-button>
        </template>
      </EmptyState>
      <EmptyState
        v-else-if="!rows.length && !loading"
        description="该时间段没有坐席在线记录"
      >
        <template #action>
          <a-button type="link" @click="fetchWorktime">重新加载</a-button>
        </template>
      </EmptyState>

      <a-table
        v-else-if="!isMobile"
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="{ pageSize: 15, hideOnSinglePage: true }"
        row-key="seatId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'seat'">
            <div class="wt-seat">{{ (record as CdrSeatWorktime).seatNo }}</div>
            <div class="wt-name">{{ (record as CdrSeatWorktime).name }}</div>
          </template>
          <template v-else-if="column.key === 'onlineSeconds'">{{ formatSeconds((record as CdrSeatWorktime).onlineSeconds) }}</template>
          <template v-else-if="column.key === 'talkSeconds'">{{ formatSeconds((record as CdrSeatWorktime).talkSeconds) }}</template>
          <template v-else-if="column.key === 'busySeconds'">{{ formatSeconds((record as CdrSeatWorktime).busySeconds) }}</template>
          <template v-else-if="column.key === 'planSeconds'">
            <span v-if="(record as CdrSeatWorktime).planSeconds > 0">{{ formatSeconds((record as CdrSeatWorktime).planSeconds) }}</span>
            <span v-else class="wt-muted">未排班</span>
            <div v-if="isAbsent(record as CdrSeatWorktime)" class="wt-absent">未出勤</div>
          </template>
          <template v-else-if="column.key === 'diffSeconds'">
            <span :class="diffTone((record as CdrSeatWorktime).diffSeconds)">{{ formatSigned((record as CdrSeatWorktime).diffSeconds) }}</span>
          </template>
          <template v-else-if="column.key === 'idleSeconds'">{{ formatSeconds((record as CdrSeatWorktime).idleSeconds) }}</template>
          <template v-else-if="column.key === 'occupancyRate'">
            <div class="wt-meter">
              <BarMeter
                :value="(record as CdrSeatWorktime).occupancyRate"
                :max="100"
                :tone="meterTone((record as CdrSeatWorktime).occupancyRate)"
              />
              <span class="wt-meter__text">{{ rateText((record as CdrSeatWorktime).occupancyRate) }}</span>
            </div>
          </template>
        </template>
      </a-table>

      <MobileCardList v-else :items="rows" :loading="loading" empty-description="该时间段没有坐席在线记录">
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
              <span>计划时长</span>
              <b>{{ item.planSeconds > 0 ? formatSeconds(item.planSeconds) : '未排班' }}</b>
            </div>
            <div class="xf-mcard__row">
              <span>偏差</span>
              <b :class="diffTone(item.diffSeconds)">{{ formatSigned(item.diffSeconds) }}</b>
            </div>
            <div class="xf-mcard__row">
              <span>占用率</span>
              <b :class="rateTone(item.occupancyRate)">{{ rateText(item.occupancyRate) }}</b>
            </div>
            <div v-if="isAbsent(item)" class="xf-mcard__absent">已排班但统计区间内没有在线记录（未出勤）</div>
          </div>
        </template>
      </MobileCardList>
      <div class="work-foot">口径：在线 = 非离线状态累计；示忙 = 小休 + 话后处理；占用率 =（通话 + 示忙）/ 在线；计划 = 排班班次按统计区间裁剪；偏差 = 在线 - 计划；达成率 = 在线 / 计划。缺勤行列出已排班但未出勤的坐席。</div>
    </div>
  </div>
</template>

<style scoped lang="less">
.stats-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
}

@media (max-width: 1100px) {
  .stats-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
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
    color: var(--xf-text-1);
    word-break: break-all;
  }

  &__foot {
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }
}

.wt-seat {
  font-size: var(--xf-font);
  color: var(--xf-text-1);
}

.wt-name {
  margin-top: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.wt-muted {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.wt-absent {
  margin-top: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  color: var(--xf-danger);
}

.xf-mcard__absent {
  margin-top: var(--xf-gap-xs);
  padding: var(--xf-gap-xs) var(--xf-gap-sm);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-danger-tint);
  font-size: var(--xf-font-xs);
  color: var(--xf-danger);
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
    font-size: var(--xf-font-sm);
    color: var(--xf-text-2);
  }
}

.work-foot {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}
</style>
