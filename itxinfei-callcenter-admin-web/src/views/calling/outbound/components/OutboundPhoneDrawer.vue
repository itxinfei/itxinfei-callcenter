<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { Refresh, Upload } from '@element-plus/icons-vue'
import {
  OUTBOUND_CALL_RESULT_OPTIONS,
  OUTBOUND_PHONE_STATUS_OPTIONS,
  PACING_MIN_SAMPLE,
  getOutboundStats,
  importOutboundPhones,
  pageOutboundPhones,
  removeOutboundPhone,
  type OutboundPhone,
  type OutboundPhoneQuery,
  type OutboundStats,
  type OutboundTask
} from '@/apis/outbound'
import { confirmAction } from '@/utils/confirm'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import ListTable from '@/components/ListTable.vue'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { usePagedList } from '@/composables/usePagedList'
import { useViewport } from '@/composables/useViewport'
import { OUTBOUND_PHONE_STATUS_COLOR, xfTagType } from '@/consts/status'
import OutboundCallbackDialog from './OutboundCallbackDialog.vue'

const props = defineProps<{
  open: boolean
  task: OutboundTask | null
  isMobile: boolean
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  /** 号码增删后父页刷新任务列表（进度/总数会变） */
  changed: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const stats = ref<OutboundStats | null>(null)
const {
  loading: phoneLoading,
  list: phoneList,
  total: phoneTotal,
  query: phoneQuery,
  reload: loadPhones,
  search: searchPhones,
  reset: resetPhoneQuery,
  onPageChange: handlePhoneTableChange
} = usePagedList<OutboundPhoneQuery & { pageNum: number; pageSize: number }, OutboundPhone>({
  initialQuery: {
    phone: '',
    status: undefined as number | undefined,
    callResult: undefined as number | undefined,
    pageNum: 1,
    pageSize: 20
  },
  fetcher: async (q) => {
    if (!props.task?.id) return { list: [], total: 0 }
    const res = await pageOutboundPhones(props.task.id, { ...q })
    return { list: res.data?.list ?? [], total: res.data?.total ?? 0 }
  }
})

// ── 预测拨号展示：数据随 stats 接口下发，这里只做格式化，不重复算公式 ──
// 任务级开关优先，未配置（null）才回落全局
const pacingOn = computed(
  () => (stats.value?.taskPacingEnabled ?? stats.value?.pacingEnabled) === true
)
const pacingSourceText = computed(() => {
  if (stats.value?.taskPacingEnabled == null) return '跟随全局'
  return stats.value.taskPacingEnabled ? '本任务开启' : '本任务关闭'
})
const pacingWarmingUp = computed(() => (stats.value?.sampleSize ?? 0) < PACING_MIN_SAMPLE)
const pacingStateText = computed(() => {
  if (!pacingOn.value) return '未启用'
  return pacingWarmingUp.value ? '样本积累中 · 维持配置并发' : '运行中 · 按接通率动态调并发'
})
const pacingRateText = computed(() => {
  const rate = stats.value?.answerRate
  return rate == null ? '—' : `${Math.round(rate * 100)}%`
})
const pacingTalkText = computed(() => {
  const talk = stats.value?.avgTalkSeconds
  return talk == null ? '—' : `${talk} 秒`
})
const pacingPlanText = computed(() => {
  const planned = stats.value?.plannedConcurrency
  const max = stats.value?.robotNum
  if (planned == null) return '—'
  return max == null ? `${planned} 路` : `${planned} / ${max} 路`
})
// 结果分布占比：分母固定为已拨打，未出结果的组也计入
const distPct = (count: number) => {
  const played = stats.value?.played ?? 0
  return played > 0 ? `${Math.round((count / played) * 100)}%` : '—'
}

const importVisible = ref(false)
const importText = ref('')
const importParamsText = ref('')
const importing = ref(false)

const callbackVisible = ref(false)
const callbackPhone = ref('')

/** 打开抽屉即回到初始筛选并重新取号码与统计，与原「号码」入口行为一致 */
watch(
  () => props.open,
  async (value) => {
    if (!value) return
    importVisible.value = false
    importText.value = ''
    importParamsText.value = ''
    resetFieldErrors()
    await Promise.all([resetPhoneQuery(), loadStats()])
  }
)

async function loadStats() {
  if (!props.task?.id) return
  try {
    const res = await getOutboundStats(props.task.id)
    stats.value = res.data ?? null
  } catch (e) {
    stats.value = null
  }
}

function toggleImport() {
  importVisible.value = !importVisible.value
  if (importVisible.value) resetFieldErrors()
}

async function submitImport() {
  if (!props.task?.id) return
  resetFieldErrors()
  if (!importText.value.trim()) {
    failField('importText', '请先粘贴号码')
    return
  }
  let params: Record<string, unknown> | null = null
  const text = importParamsText.value.trim()
  if (text) {
    try {
      const parsed = JSON.parse(text) as unknown
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        failField('importParamsText', '共享参数必须是 JSON 对象')
        return
      }
      params = parsed as Record<string, unknown>
    } catch {
      failField('importParamsText', '共享参数不是合法 JSON')
      return
    }
  }
  importing.value = true
  try {
    const res = await importOutboundPhones(props.task.id, importText.value, params)
    const result = res.data ?? { imported: 0, dncBlocked: 0, duplicateSkipped: 0 }
    if (result.imported > 0) {
      const parts = [`已导入 ${result.imported} 个号码`]
      if (result.dncBlocked > 0) parts.push(`禁呼剔除 ${result.dncBlocked}`)
      if (result.duplicateSkipped > 0) parts.push(`重复跳过 ${result.duplicateSkipped}`)
      message.success(parts.join('，'))
    } else if (result.dncBlocked > 0) {
      message.warning(`未导入：${result.dncBlocked} 个号码命中禁呼名单`)
    } else {
      message.warning('没有新增号码，可能全部与已有号码重复')
    }
    importVisible.value = false
    importText.value = ''
    importParamsText.value = ''
    emit('changed')
    await Promise.all([loadPhones(), loadStats()])
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    importing.value = false
  }
}

function confirmRemovePhone(phone: OutboundPhone) {
  confirmAction({
    title: '删除号码',
    okText: '删除',
    content: `确认从任务中删除 ${phone.phone}？`,
    okType: 'danger',
    onOk: async () => {
      if (!props.task?.id) return
      try {
        await removeOutboundPhone(props.task.id, phone.id)
        message.success(`已删除号码 ${phone.phone}`)
        emit('changed')
        await Promise.all([loadPhones(), loadStats()])
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function openCallback(record: OutboundPhone) {
  if (!props.task) return
  callbackPhone.value = record.phone
  callbackVisible.value = true
}

async function refreshAfterCallback() {
  await Promise.all([loadPhones(), loadStats()])
}

function phoneStatusLabel(status?: number) {
  return OUTBOUND_PHONE_STATUS_OPTIONS.find((item) => item.value === status)?.label || '未拨打'
}

function callResultLabel(result?: number) {
  if (result === null || result === undefined) return '—'
  return OUTBOUND_CALL_RESULT_OPTIONS.find((item) => item.value === result)?.label || String(result)
}

/** 1200 以下内容区不到 960：主表收掉「呼出模板/外呼线路/启动方式」，号码表收掉「次数/链路ID」 */
const { isMobile: isNarrowTable } = useViewport(1200)

/** 列定义：窄屏（<1200）收掉模板/线路，保留完成一屏任务最关键的几列 */
interface ListColumn {
  key: string
  label: string
  width?: number
  align?: 'left' | 'center' | 'right'
  tooltip?: boolean
}

const phoneColumns = computed<ListColumn[]>(() =>
  isNarrowTable.value
    ? [
        { key: 'phone', label: '号码', width: 120 },
        { key: 'status', label: '拨打状态', width: 90 },
        { key: 'callResult', label: '拨打结果', width: 100 },
        { key: 'callTime', label: '拨打时间', width: 130 },
        { key: 'actions', label: '操作', width: 158 }
      ]
    : [
        { key: 'phone', label: '号码' },
        { key: 'status', label: '拨打状态' },
        { key: 'callResult', label: '拨打结果' },
        { key: 'count', label: '次数', align: 'right' },
        { key: 'callTime', label: '拨打时间' },
        { key: 'linkedId', label: '链路ID' },
        { key: 'actions', label: '操作', width: 158 }
      ]
)
</script>

<template>
  <el-drawer v-model="visible" :title="`号码管理 · ${task?.name || ''}`" :size="isMobile ? '100%' : 720">
    <div class="stats">
      <div class="stat">
        <span class="stat__label">总号码</span>
        <span class="stat__value">{{ stats?.total ?? 0 }}</span>
      </div>
      <div class="stat">
        <span class="stat__label">待拨打</span>
        <span class="stat__value">{{ stats?.wait ?? 0 }}</span>
      </div>
      <div class="stat">
        <span class="stat__label">已拨打</span>
        <span class="stat__value">{{ stats?.played ?? 0 }}</span>
      </div>
      <div class="stat">
        <span class="stat__label">拨打中</span>
        <span class="stat__value">{{ stats?.playing ?? 0 }}</span>
      </div>
    </div>

    <!-- 结果分布：与号码列表按「拨打结果」筛选同源，各计数之和等于已拨打 -->
    <div v-if="stats?.resultDist?.length" class="dist">
      <div class="dist__head">
        <span class="dist__title">拨打结果分布</span>
        <span class="dist__hint">合计 {{ stats.played }} 通</span>
      </div>
      <div class="dist__items">
        <div
          v-for="item in stats.resultDist"
          :key="item.callResult ?? 'unknown'"
          class="dist__item"
        >
          <span class="dist__label">{{ item.callResultName }}</span>
          <span class="dist__value">{{ item.count }}</span>
          <span class="dist__pct">{{ distPct(item.count) }}</span>
        </div>
      </div>
    </div>

    <!-- 预测拨号：开关与样本由调度器同源的 stats 接口下发，样本不足时如实说明而不是显示空数据 -->
    <div class="pacing" :class="{ 'is-off': !pacingOn }">
      <div class="pacing__head">
        <span class="pacing__title">预测拨号</span>
        <span class="pacing__state">{{ pacingStateText }}</span>
      </div>
      <template v-if="pacingOn">
        <div class="pacing__items">
          <div class="pacing__item">
            <span class="pacing__label">样本量</span>
            <span class="pacing__value">{{ stats?.sampleSize ?? 0 }}</span>
          </div>
          <div class="pacing__item">
            <span class="pacing__label">接通率</span>
            <span class="pacing__value">{{ pacingRateText }}</span>
          </div>
          <div class="pacing__item">
            <span class="pacing__label">平均时长</span>
            <span class="pacing__value">{{ pacingTalkText }}</span>
          </div>
          <div class="pacing__item">
            <span class="pacing__label">建议并发</span>
            <span class="pacing__value">{{ pacingPlanText }}</span>
          </div>
        </div>
        <p class="pacing__hint">
          <template v-if="pacingWarmingUp">样本不满 {{ PACING_MIN_SAMPLE }} 通前维持配置并发，攒够后由调度器动态调整。</template>
          <template v-else>按最近一段接通率动态调整并发，上限 {{ stats?.robotNum ?? '—' }} 路；当前 {{ pacingSourceText }}，未配置时跟随全局 itxinfei-callcenter.outbound.pacing.enabled。</template>
        </p>
      </template>
      <p v-else class="pacing__hint">
        当前按任务配置的固定并发 {{ stats?.robotNum ?? '—' }} 路外呼；预测拨号任务级开关：{{ pacingSourceText }}，也可在任务编辑里切换。
      </p>
    </div>

    <div class="toolbar">
      <el-input class="xf-w-150" v-model="phoneQuery.phone" clearable placeholder="号码" />
      <el-select class="xf-w-130" v-model="phoneQuery.status" clearable placeholder="拨打状态">
        <el-option v-for="(opt, optIdx) in OUTBOUND_PHONE_STATUS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
      </el-select>
      <el-select class="xf-w-140" v-model="phoneQuery.callResult" clearable placeholder="拨打结果">
        <el-option v-for="(opt, optIdx) in OUTBOUND_CALL_RESULT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
      </el-select>
      <el-button type="primary" @click="searchPhones">查询</el-button>
      <el-button @click="resetPhoneQuery">
        <Refresh />
        重置
      </el-button>
      <div class="toolbar__right">
        <el-button
          type="primary"
          :disabled="task?.status === 1"
          @click="toggleImport"
        >
          <Upload />
          导入号码
        </el-button>
      </div>
    </div>

    <div v-if="importVisible" class="import-panel">
      <el-alert
        v-if="task?.status === 1"
        type="warning"
        show-icon
        title="任务进行中不能导入号码，请先暂停"
      />
      <el-form label-position="top">
        <el-form-item
          label="号码"
          :error="fieldHelp('importText')"
        >
          <el-input
            type="textarea"
            v-model="importText"
            :rows="4"
            placeholder="一行一个号码，也支持逗号/分号分隔；单次最多 5000 个，支持 5-11 位数字，可带 +86"
          />
        </el-form-item>
        <el-form-item
          label="整批共享参数（可选）"
          :error="fieldHelp('importParamsText')"
        >
          <el-input
            type="textarea"
            v-model="importParamsText"
            class="params"
            :rows="2"
            placeholder='JSON 对象，如 {"play":"您好","userId":"123"}'
          />
        </el-form-item>
      </el-form>
      <div class="import-actions">
        <el-button type="primary" :loading="importing" :disabled="task?.status === 1" @click="submitImport">
          导入
        </el-button>
        <el-button @click="importVisible = false">取消</el-button>
      </div>
    </div>

    <ListTable
      :columns="phoneColumns"
      :data="phoneList"
      :loading="phoneLoading"
      row-key="id"
      size="small"
    >
      <template #status="{ row }">
        <el-tag :type="xfTagType(OUTBOUND_PHONE_STATUS_COLOR[row.status ?? 0])">{{ phoneStatusLabel(row.status) }}</el-tag>
      </template>
      <template #callResult="{ row }">{{ callResultLabel(row.callResult) }}</template>
      <template #linkedId="{ row }"><span class="mono">{{ row.linkedId || '—' }}</span></template>
      <template #actions="{ row }">
        <el-space>
          <a v-if="row.status === 0" class="danger-link" @click="confirmRemovePhone(row)">删除</a>
          <a v-if="row.status !== 2" @click="openCallback(row)">预约回拨</a>
          <span v-if="row.status === 2" class="sub">拨打中</span>
        </el-space>
      </template>
      <template #empty>
        <EmptyState description="还没有号码，先导入一批">
          <template #action>
            <el-button type="link" :disabled="task?.status === 1" @click="toggleImport">导入号码</el-button>
          </template>
        </EmptyState>
      </template>
    </ListTable>
    <ListPager
      :page-num="phoneQuery.pageNum"
      :page-size="phoneQuery.pageSize"
      :total="phoneTotal"
      @change="handlePhoneTableChange"
    />
  </el-drawer>

  <OutboundCallbackDialog
    v-model:open="callbackVisible"
    :task-id="task?.id"
    :phone="callbackPhone"
    @saved="refreshAfterCallback"
  />
</template>

<style scoped lang="less">
@import './outbound-table.less';

.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);
}

.stat {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  padding: var(--xf-gap-md) var(--xf-gap-md);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
  border: 1px solid var(--xf-border);
}

.stat__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.stat__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-xl);
  font-weight: 600;
  line-height: 1.2;
}

/* 结果分布：与统计卡片同层的条目区，计数之和恒等于已拨打 */
.dist {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
}

.dist__head {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap);
}

.dist__title {
  color: var(--xf-text-1);
  font-size: var(--xf-font-sm);
  font-weight: 600;
}

.dist__hint {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.dist__items {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.dist__item {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.dist__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dist__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-lg);
  font-weight: 600;
  line-height: 1.2;
}

.dist__pct {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

/* 预测拨号：与统计卡片同层的一行说明区，未启用时整块弱化，不摆空数据 */
.pacing {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
}

.pacing.is-off {
  background: transparent;
}

.pacing__head {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap);
}

.pacing__title {
  color: var(--xf-text-1);
  font-size: var(--xf-font-sm);
  font-weight: 600;
}

.pacing__state {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.pacing__items {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.pacing__item {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.pacing__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.pacing__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-lg);
  font-weight: 600;
  line-height: 1.2;
}

.pacing__hint {
  margin-top: var(--xf-gap-xs);
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
  line-height: 1.6;
}

@media (max-width: 768px) {
  .pacing__items,
  .dist__items {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.import-panel {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
  border: 1px solid var(--xf-border);

  .params {
    margin-top: var(--xf-gap-xs);
  }
}

.import-actions {
  display: flex;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
}
</style>
