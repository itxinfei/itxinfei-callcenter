<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { DeleteOutlined, EyeOutlined, PlusOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import {
  QUALITY_DIMENSIONS,
  QUALITY_LEVEL_COLORS,
  QUALITY_LEVEL_LABELS,
  createQualitySample,
  getQualitySampleItems,
  pageQualitySample,
  removeQualitySample,
  reviewQualitySampleItem,
  runQualitySample,
  type QualityReviewPayload,
  type QualitySample,
  type QualitySampleItem
} from '@/apis/quality'
import { getErrorMessage } from '@/utils/error'
import { getUser } from '@/utils/auth'
import { useFieldErrors } from '@/composables/useFieldErrors'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出任务列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有任务" */
const loadError = ref(false)
const list = ref<QualitySample[]>([])
const total = ref(0)
const query = reactive({
  name: '',
  status: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

const STATUS_OPTIONS = [
  { label: '待执行', value: 0 },
  { label: '已执行', value: 1 }
]

/* 列宽预算：1024 视口侧栏展开时内容区约 688px，六列总和须 <= 它，
   否则 antd 会把「任务名称」压成两三个字（见截图验收）。
   「备注」下沉为名称列的副行，「抽取 / 成功」并入状态列副行。 */
const columns = [
  { title: '任务名称', dataIndex: 'name', width: 156 },
  { title: '比例', key: 'ratio', width: 58, align: 'right' },
  { title: '抽检区间', key: 'range', width: 158 },
  { title: '状态', key: 'status', width: 96 },
  { title: '操作', key: 'action', width: 210 }
]

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm') : String(value)
}

function rangeText(row: QualitySample) {
  if (!row.beginTime && !row.endTime) return '—'
  return `${formatTime(row.beginTime)} ~ ${formatTime(row.endTime)}`
}

const hasFilter = computed(() => Boolean(query.name.trim()) || query.status !== undefined)

const emptyText = computed(() =>
  loadError.value
    ? '抽检任务暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有抽检任务，换个条件再试'
      : '还没有抽检任务，建一个按比例自动质检'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageQualitySample({
      ...query,
      name: query.name.trim() || undefined
    })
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
  query.status = undefined
  query.pageNum = 1
  fetchList()
}

function onTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

// ── 新建抽检任务：只登记，执行走列表里的「执行」按钮 ──
const formVisible = ref(false)
const formLoading = ref(false)
const form = reactive({
  name: '',
  ratio: 10,
  range: [] as string[],
  remark: ''
})

const { fail, reset: resetFieldErrors, status, help } = useFieldErrors()

function openCreate() {
  resetFieldErrors()
  form.name = ''
  form.ratio = 10
  // a-range-picker 配了 value-format，v-model 收的是字符串
  form.range = [
    dayjs().subtract(7, 'day').startOf('day').format('YYYY-MM-DD HH:mm:ss'),
    dayjs().endOf('day').format('YYYY-MM-DD HH:mm:ss')
  ]
  form.remark = ''
  formVisible.value = true
}

function validateForm() {
  if (!form.name.trim()) return fail('name', '请填写任务名称')
  if (form.ratio < 1 || form.ratio > 100) return fail('ratio', '抽检比例需在 1-100 之间')
  if (!form.range.length || !form.range[0] || !form.range[1]) return fail('range', '请选择抽检通话的时间范围')
  if (dayjs(form.range[0]).isAfter(dayjs(form.range[1]))) return fail('range', '起始时间不能晚于结束时间')
  return false
}

async function submit() {
  if (validateForm()) return
  resetFieldErrors()
  formLoading.value = true
  try {
    await createQualitySample({
      name: form.name.trim(),
      ratio: Number(form.ratio),
      beginTime: dayjs(form.range[0]).format('YYYY-MM-DD HH:mm:ss'),
      endTime: dayjs(form.range[1]).format('YYYY-MM-DD HH:mm:ss'),
      remark: form.remark.trim()
    })
    message.success('抽检任务已创建，点「执行」开始抽样')
    formVisible.value = false
    query.pageNum = 1
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRun(record: QualitySample) {
  confirmAction({
    title: '执行抽检',
    content: `按 ${record.ratio}% 的比例从 ${rangeText(record)} 的已接通通话里随机抽取并逐条自动质检，确认执行？`,
    okText: '执行',
    async onOk() {
      try {
        await runQualitySample(record.id as Id)
        message.success('抽检完成，可查看明细复核')
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function confirmRemove(record: QualitySample) {
  confirmAction({
    title: '删除抽检任务',
    content: `确认删除「${record.name}」？明细一并清除，不可恢复。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeQualitySample(record.id as Id)
        message.success('抽检任务已删除')
        if (list.value.length === 1 && query.pageNum > 1) {
          query.pageNum -= 1
        }
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

// ── 抽检明细 + 人工复核 ──
const detailVisible = ref(false)
const detailLoading = ref(false)
const detailError = ref(false)
const currentSample = ref<QualitySample | null>(null)
const items = ref<QualitySampleItem[]>([])
const itemTotal = ref(0)
const itemQuery = reactive({ pageNum: 1, pageSize: 10 })

/* 列宽预算：弹窗 960、内容区约 928；固定列合计 682，剩余全给「复核意见」自适应 */
const itemColumns = [
  { title: '客户号码', dataIndex: 'phone', width: 120 },
  { title: '拨打时间', key: 'callTime', width: 140 },
  { title: '总分', key: 'totalScore', width: 64, align: 'right' },
  { title: '五维得分', key: 'dims', width: 108, align: 'right' },
  { title: '等级', key: 'level', width: 84 },
  { title: '复核状态', key: 'reviewStatus', width: 90 },
  { title: '复核意见', dataIndex: 'reviewComment', ellipsis: true },
  { title: '操作', key: 'action', width: 76 }
]

const itemPagination = computed(() => ({
  current: itemQuery.pageNum,
  pageSize: itemQuery.pageSize,
  total: itemTotal.value,
  showSizeChanger: false,
  showTotal: (value: number) => `共 ${value} 条`
}))

function levelLabel(value?: number) {
  return QUALITY_LEVEL_LABELS[Number(value)] ?? '—'
}

function levelColor(value?: number) {
  return QUALITY_LEVEL_COLORS[Number(value)] ?? 'default'
}

/** 五维紧凑显示：服务/业务/规范/情绪/记录 顺序固定；悬停与移动端长文给全称 */
function dimensionText(item: QualitySampleItem) {
  return [item.scoreService, item.scoreBusiness, item.scoreStandard, item.scoreEmotion, item.scoreRecord]
    .map((value) => (value === undefined || value === '' ? '—' : value))
    .join('/')
}

function dimensionTitle(item: QualitySampleItem) {
  const values = dimensionText(item).split('/')
  return QUALITY_DIMENSIONS.map((dim, index) => `${dim.label} ${values[index] ?? '—'}`).join(' · ')
}

async function openDetail(record: QualitySample) {
  currentSample.value = record
  itemQuery.pageNum = 1
  detailVisible.value = true
  detailError.value = false
  await fetchItems()
}

async function fetchItems() {
  const sample = currentSample.value
  if (!sample?.id) return
  detailLoading.value = true
  detailError.value = false
  try {
    const res = await getQualitySampleItems(sample.id as Id, {
      pageNum: itemQuery.pageNum,
      pageSize: itemQuery.pageSize
    })
    items.value = res.data?.list ?? []
    itemTotal.value = res.data?.total ?? 0
  } catch (e) {
    items.value = []
    itemTotal.value = 0
    detailError.value = true
    message.error(getErrorMessage(e))
  } finally {
    detailLoading.value = false
  }
}

function onItemTableChange(page: { current?: number; pageSize?: number }) {
  itemQuery.pageNum = page.current ?? 1
  itemQuery.pageSize = page.pageSize ?? 10
  fetchItems()
}

function handleItemMobilePage(page: number) {
  itemQuery.pageNum = page
  fetchItems()
}

// ── 复核：五维改分 + 复核人 + 意见，提交后回写质检记录并标记已复核 ──
const reviewVisible = ref(false)
const reviewLoading = ref(false)
const reviewingItem = ref<QualitySampleItem | null>(null)
const reviewForm = reactive({
  scoreService: 16,
  scoreBusiness: 16,
  scoreStandard: 16,
  scoreEmotion: 16,
  scoreRecord: 16,
  reviewer: '',
  comment: ''
})

const SCORE_FIELDS = ['scoreService', 'scoreBusiness', 'scoreStandard', 'scoreEmotion', 'scoreRecord'] as const
const reviewRows = SCORE_FIELDS.map((field, index) => ({ field, label: QUALITY_DIMENSIONS[index].label }))

function openReview(item: QualitySampleItem) {
  resetFieldErrors()
  reviewingItem.value = item
  // 默认按 AI 原分预填，复核人只改该改的项；填过意见的带回来
  reviewForm.scoreService = Number(item.scoreService ?? 16)
  reviewForm.scoreBusiness = Number(item.scoreBusiness ?? 16)
  reviewForm.scoreStandard = Number(item.scoreStandard ?? 16)
  reviewForm.scoreEmotion = Number(item.scoreEmotion ?? 16)
  reviewForm.scoreRecord = Number(item.scoreRecord ?? 16)
  reviewForm.reviewer = getUser()?.userName || getUser()?.loginId || ''
  reviewForm.comment = item.reviewComment ?? ''
  reviewVisible.value = true
}

function validateReview() {
  for (const row of reviewRows) {
    const value = Number(reviewForm[row.field])
    if (Number.isNaN(value) || value < 0 || value > 20) {
      return fail('score', `「${row.label}」得分需在 0-20 之间`)
    }
  }
  if (!reviewForm.reviewer.trim()) return fail('reviewer', '请填写复核人')
  return false
}

async function submitReview() {
  const item = reviewingItem.value
  if (!item?.id) return
  if (validateReview()) return
  resetFieldErrors()
  reviewLoading.value = true
  try {
    const payload: QualityReviewPayload = {
      scoreService: Number(reviewForm.scoreService),
      scoreBusiness: Number(reviewForm.scoreBusiness),
      scoreStandard: Number(reviewForm.scoreStandard),
      scoreEmotion: Number(reviewForm.scoreEmotion),
      scoreRecord: Number(reviewForm.scoreRecord),
      reviewer: reviewForm.reviewer.trim(),
      comment: reviewForm.comment.trim()
    }
    await reviewQualitySampleItem(item.id as Id, payload)
    message.success('复核已提交')
    reviewVisible.value = false
    fetchItems()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    reviewLoading.value = false
  }
}

onMounted(() => {
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">任务名称</span>
            <a-input class="xf-w-130" v-model:value="query.name" allow-clear placeholder="请输入任务名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">状态</span>
            <a-select class="xf-w-90" v-model:value="query.status" allow-clear placeholder="全部" :options="STATUS_OPTIONS" />
          </div>
        </template>
        <a-button type="primary" @click="search">
          <SearchOutlined />
          查询
        </a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建抽检任务' }}
          </a-button>
        </div>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'ratio'">{{ record.ratio }}%</template>
          <template v-else-if="column.key === 'range'">{{ rangeText(record) }}</template>
          <template v-else-if="column.dataIndex === 'name'">
            <div class="cell-main" :title="record.name">{{ record.name }}</div>
            <div class="cell-sub" :title="record.remark">{{ record.remark || '—' }}</div>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="Number(record.status) === 1 ? 'success' : 'default'">
              {{ Number(record.status) === 1 ? '已执行' : '待执行' }}
            </a-tag>
            <div class="cell-sub">抽 {{ record.totalCount }} / 成 {{ record.successCount }}</div>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openDetail(record)">
                <EyeOutlined />
                明细
              </a>
              <a-dropdown v-if="Number(record.status) !== 1">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="run" @click="confirmRun(record)">执行</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
              <a class="danger-link" @click="confirmRemove(record)">
                <DeleteOutlined />
                删除
              </a>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建抽检任务</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.name }}</div>
              <div class="xf-mcard__sub">
                {{ item.ratio }}% · {{ rangeText(item) }}
              </div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>状态</span>
                <b>{{ Number(item.status) === 1 ? '已执行' : '待执行' }}</b>
              </div>
              <div class="xf-mcard__row"><span>抽取 / 成功</span><b>{{ item.totalCount }} / {{ item.successCount }}</b></div>
              <div class="xf-mcard__row"><span>备注</span><b>{{ item.remark || '—' }}</b></div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" @click="openDetail(item)">明细</a-button>
              <a-dropdown v-if="Number(item.status) !== 1" :trigger="['click']">
                <a-button size="small">更多</a-button>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="run" @click="confirmRun(item)">执行</a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
              <a-button size="small" danger @click="confirmRemove(item)">删除</a-button>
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

    <a-modal
      v-model:open="formVisible"
      title="新建抽检任务"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-form-item label="任务名称" required :validate-status="status('name')" :help="help('name')">
          <a-input v-model:value="form.name" :maxlength="64" placeholder="如 12 月第一周呼入抽检" />
        </a-form-item>
        <a-form-item label="抽检比例（%）" required :validate-status="status('ratio')" :help="help('ratio')">
          <a-input-number v-model:value="form.ratio" :min="1" :max="100" :precision="0" class="xf-w-130" />
          <div class="form-hint">从该时间段已接通且未质检的通话里随机抽取，比例越大抽样越多。</div>
        </a-form-item>
        <a-form-item label="抽检通话时间范围" required :validate-status="status('range')" :help="help('range')">
          <a-range-picker
            v-model:value="form.range"
            show-time
            format="YYYY-MM-DD HH:mm:ss"
            class="xf-w-full"
            :placeholder="['起始时间', '结束时间']"
          />
        </a-form-item>
        <a-form-item label="备注">
          <a-textarea v-model:value="form.remark" :rows="3" :maxlength="200" placeholder="抽检目的、重点关注项" />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="detailVisible"
      :title="`抽检明细 · ${currentSample?.name ?? ''}`"
      width="960px"
      :footer="null"
    >
      <a-spin :spinning="detailLoading">
        <a-table
          v-if="!isMobile"
          :columns="itemColumns"
          :data-source="items"
          :pagination="itemPagination"
          row-key="id"
          size="small"
          @change="onItemTableChange"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'callTime'">{{ formatTime(record.callTime) }}</template>
            <template v-else-if="column.key === 'totalScore'">
              <b>{{ record.totalScore ?? '—' }}</b>
            </template>
            <template v-else-if="column.key === 'dims'">
              <span class="dim-score" :title="dimensionTitle(record)">{{ dimensionText(record) }}</span>
            </template>
            <template v-else-if="column.key === 'level'">
              <a-tag :color="levelColor(record.level)">{{ levelLabel(record.level) }}</a-tag>
            </template>
            <template v-else-if="column.key === 'reviewStatus'">
              <a-tag :color="Number(record.status) === 1 ? 'success' : 'warning'">
                {{ Number(record.status) === 1 ? '已复核' : '待复核' }}
              </a-tag>
              <div class="cell-sub">{{ record.reviewer || '—' }}</div>
            </template>
            <template v-else-if="column.dataIndex === 'reviewComment'">{{ record.reviewComment || '—' }}</template>
            <template v-else-if="column.dataIndex === 'phone'">{{ record.phone || '—' }}</template>
            <template v-else-if="column.key === 'action'">
              <a v-if="Number(record.status) !== 1" @click="openReview(record)">复核</a>
              <span v-else class="reviewed-text">已复核</span>
            </template>
          </template>
          <template #emptyText>
            <EmptyState
              :description="detailError ? '明细暂时取不到，稍后重试' : '任务尚未执行或没有抽到通话'"
            >
              <template #action>
                <a-button v-if="detailError" type="link" @click="fetchItems">重新加载</a-button>
              </template>
            </EmptyState>
          </template>
        </a-table>

        <template v-else>
          <MobileCardList
            :items="items"
            :loading="detailLoading"
            :empty-description="detailError ? '明细暂时取不到，稍后重试' : '任务尚未执行或没有抽到通话'"
          >
            <template #item="{ item }">
              <div class="xf-mcard__head">
                <div class="xf-mcard__title">{{ item.phone || '未知号码' }}</div>
                <div class="xf-mcard__sub">{{ formatTime(item.callTime) }}</div>
              </div>
              <div class="xf-mcard__rows">
                <div class="xf-mcard__row"><span>总分 / 等级</span><b>{{ item.totalScore ?? '—' }} · {{ levelLabel(item.level) }}</b></div>
                <div class="xf-mcard__row">
                  <span>五维得分</span>
                  <b :title="dimensionTitle(item)">{{ dimensionText(item) }}</b>
                </div>
                <div class="xf-mcard__row">
                  <span>复核状态</span>
                  <b>{{ Number(item.status) === 1 ? '已复核' : '待复核' }}</b>
                </div>
                <div class="xf-mcard__row"><span>复核人</span><b>{{ item.reviewer || '—' }}</b></div>
                <div class="xf-mcard__row"><span>复核意见</span><b>{{ item.reviewComment || '—' }}</b></div>
              </div>
              <div class="xf-mcard__actions">
                <a-button v-if="Number(item.status) !== 1" size="small" type="primary" @click="openReview(item)">复核</a-button>
              </div>
            </template>
          </MobileCardList>
          <MobilePager
            :page-num="itemQuery.pageNum"
            :page-size="itemQuery.pageSize"
            :total="itemTotal"
            @change="handleItemMobilePage"
          />
        </template>
      </a-spin>
    </a-modal>

    <a-modal
      v-model:open="reviewVisible"
      title="复核改分"
      :confirm-loading="reviewLoading"
      width="640px"
      ok-text="复核"
      @ok="submitReview"
    >
      <a-form layout="vertical">
        <div class="review-head">
          正在复核通话 {{ reviewingItem?.callId }}（原总分 {{ reviewingItem?.totalScore ?? '—' }}）
        </div>
        <div class="review-grid" :class="{ 'has-error': !!help('score') }">
          <div v-for="row in reviewRows" :key="row.field" class="review-row">
            <span class="review-row__label">{{ row.label }}</span>
            <a-input-number v-model:value="reviewForm[row.field]" :min="0" :max="20" :precision="0" class="xf-w-90" />
          </div>
        </div>
        <div v-if="help('score')" class="field-help">{{ help('score') }}</div>
        <a-form-item label="复核人" required :validate-status="status('reviewer')" :help="help('reviewer')">
          <a-input v-model:value="reviewForm.reviewer" :maxlength="64" placeholder="默认当前登录人" />
        </a-form-item>
        <a-form-item label="复核意见">
          <a-textarea v-model:value="reviewForm.comment" :rows="3" :maxlength="200" placeholder="改分依据、是否维持原判" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger);
}

.form-hint {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.review-head {
  margin-bottom: var(--xf-gap-md);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.review-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
}

.review-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);

  &__label {
    font-size: var(--xf-font-sm);
    color: var(--xf-text-1);
  }
}

.field-help {
  margin-bottom: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-danger);
}

.review-grid.has-error .ant-input-number {
  border-color: var(--xf-danger);
}

.reviewed-text {
  color: var(--xf-text-3);
}

.dim-score {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

/* 表格主副双行单元格：名称 + 备注、状态 + 抽取数 */
.cell-main {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.cell-sub {
  margin-top: var(--xf-gap-xs);
  overflow: hidden;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  white-space: nowrap;
  text-overflow: ellipsis;
}

@media (max-width: 900px) {
  .review-grid {
    grid-template-columns: 1fr;
  }
}
</style>
