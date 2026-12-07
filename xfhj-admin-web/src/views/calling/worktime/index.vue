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

/** 总览由当前结果集前端聚合，避免再开一个后端接口 */
const onlineSeats = computed(() => rows.value.length)
const totalOnline = computed(() => rows.value.reduce((sum, row) => sum + row.onlineSeconds, 0))
const totalTalk = computed(() => rows.value.reduce((sum, row) => sum + row.talkSeconds, 0))
const avgOccupancy = computed(() => {
  if (!rows.value.length) return 0
  const online = rows.value.reduce((sum, row) => sum + row.onlineSeconds, 0)
  if (!online) return 0
  const engaged = rows.value.reduce((sum, row) => sum + row.talkSeconds + row.busySeconds, 0)
  return Math.round((engaged / online) * 10000) / 100
})

/** 工时表：7 列合计约 830；窄屏收掉「空闲」一列 */
const columns = computed(() => {
  const base = [
    { title: '坐席', key: 'seat', width: 150 },
    { title: '分机', dataIndex: 'extension', width: 90 },
    { title: '在线', key: 'onlineSeconds', width: 100, align: 'right' as const },
    { title: '通话', key: 'talkSeconds', width: 100, align: 'right' as const },
    { title: '示忙', key: 'busySeconds', width: 100, align: 'right' as const }
  ]
  if (isNarrowTable.value) return [...base, { title: '占用率', key: 'occupancyRate', width: 220 }]
  return [...base, { title: '空闲', key: 'idleSeconds', width: 100, align: 'right' as const }, { title: '占用率', key: 'occupancyRate', width: 220 }]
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
        message="数据来自坐席状态流水 call_seat_state_log：在线为离线之外的累计时长，示忙包含小休与话后处理，占用率 =(通话 + 示忙)/ 在线。整天离线的坐席不出现在明细里。"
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
              <span>占用率</span>
              <b :class="rateTone(item.occupancyRate)">{{ rateText(item.occupancyRate) }}</b>
            </div>
          </div>
        </template>
      </MobileCardList>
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
