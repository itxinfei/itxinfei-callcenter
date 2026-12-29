<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, QuestionFilled, Refresh, Search, Setting, Lightning } from '@element-plus/icons-vue'
import {
  DEFAULT_QUALITY_RULES,
  QUALITY_LEVEL_COLORS,
  QUALITY_LEVEL_LABELS,
  QUALITY_LEVEL_OPTIONS,
  QUALITY_SOURCE_COLORS,
  QUALITY_SOURCE_LABELS,
  cloneQualityRules,
  getQualitySetting,
  getQualitySummary,
  pageQuality,
  parseQualityRules,
  removeQuality,
  type QualityAppeal,
  type QualityInspect,
  type QualityRules,
  type QualitySummary
} from '@/apis/quality'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'
import { formatShortTime, formatTime } from './components/quality-shared'
import QualitySettingDialog from './components/QualitySettingDialog.vue'
import QualityAutoSampleDialog from './components/QualityAutoSampleDialog.vue'
import QualityAppealsDrawer from './components/QualityAppealsDrawer.vue'
import QualityAppealFormDialog from './components/QualityAppealFormDialog.vue'
import QualityAppealReviewDialog from './components/QualityAppealReviewDialog.vue'
import QualityFormDialog from './components/QualityFormDialog.vue'

const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出质检列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有质检记录" */
const loadError = ref(false)
const list = ref<QualityInspect[]>([])
const total = ref(0)
const summaryLoading = ref(false)
const summary = ref<QualitySummary | null>(null)
const query = reactive({
  callId: '' as string,
  extension: '',
  level: undefined as number | undefined,
  inspector: '',
  pageNum: 1,
  pageSize: 20
})

/** 十列固定宽合计 1112，视口要 1384 以上才放得下（侧栏 240 + 内边距 32）；1400 以下一律走六列精简版 */
const { isMobile: isNarrowTable } = useViewport(1400)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

function levelLabel(value?: number | string) {
  if (value === undefined || value === '') return '—'
  return QUALITY_LEVEL_LABELS[Number(value)] ?? `等级 ${value}`
}

function levelColor(value?: number | string) {
  return QUALITY_LEVEL_COLORS[Number(value)] ?? 'default'
}

/** 来源：历史记录没有 source 字段，一律按人工展示 */
function sourceLabel(value?: number | string) {
  const key = value === undefined || value === '' ? 1 : Number(value)
  return QUALITY_SOURCE_LABELS[key] ?? '人工'
}

function sourceColor(value?: number | string) {
  const key = value === undefined || value === '' ? 1 : Number(value)
  return QUALITY_SOURCE_COLORS[key] ?? 'default'
}

const hasFilter = computed(
  () =>
    Boolean(query.callId.trim()) ||
    Boolean(query.extension.trim()) ||
    Boolean(query.inspector.trim()) ||
    query.level !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '质检列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有质检记录，换个条件再试'
      : '还没有质检记录，从一通有录音的通话开始'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageQuality({
      ...query,
      callId: query.callId.trim() || undefined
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

async function fetchSummary() {
  summaryLoading.value = true
  try {
    const res = await getQualitySummary()
    summary.value = res.data ?? null
  } catch (e) {
    summary.value = null
    message.error(getErrorMessage(e))
  } finally {
    summaryLoading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.callId = ''
  query.extension = ''
  query.level = undefined
  query.inspector = ''
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onTableChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

// ── 评分规则：维度名称/满分/等级线都从后台设置读，人工打分表单跟着规则走 ──
const rules = ref<QualityRules>(cloneQualityRules(DEFAULT_QUALITY_RULES))

/** 读不到设置就按内置默认，打分页面永远能开 */
async function loadRules() {
  try {
    const res = await getQualitySetting()
    rules.value = parseQualityRules(res.data?.rules)
  } catch {
    rules.value = cloneQualityRules(DEFAULT_QUALITY_RULES)
  }
}

// ── 覆盖层开关：弹层自身逻辑已抽到子组件，父页只留状态源头与联动刷新 ──
const settingOpen = ref(false)
const autoOpen = ref(false)
const appealsOpen = ref(false)
/** 申诉提交/复核后 +1，让开着的申诉抽屉重新拉一遍 */
const appealRefreshKey = ref(0)
const appealFormOpen = ref(false)
const appealTarget = ref<QualityInspect | null>(null)
const reviewOpen = ref(false)
const reviewCurrent = ref<QualityAppeal | null>(null)
const formOpen = ref(false)
const formEditingId = ref<Id | null>(null)

function openCreate() {
  formEditingId.value = null
  formOpen.value = true
}

function openEdit(record: QualityInspect) {
  if (!record.id) return
  formEditingId.value = record.id
  formOpen.value = true
}

function openAppealForm(record: QualityInspect) {
  appealTarget.value = record
  appealFormOpen.value = true
}

function openReview(row: QualityAppeal) {
  reviewCurrent.value = row
  reviewOpen.value = true
}

function onSettingSaved(next: QualityRules) {
  rules.value = cloneQualityRules(next)
}

function onAutoDone() {
  fetchList()
  fetchSummary()
}

function onAppealSubmitted() {
  // 抽屉开着就同步刷新，坐席能立刻看到自己那条待处理记录
  appealRefreshKey.value += 1
  fetchList()
}

function onReviewReviewed() {
  appealRefreshKey.value += 1
  fetchList()
}

function onFormSaved() {
  fetchList()
  fetchSummary()
}

function confirmRemove(record: QualityInspect) {
  if (!record.id) return
  confirmAction({
    title: '删除质检记录',
    content: `确认删除通话 ${record.callId} 的质检记录？删除后该通话可重新质检。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeQuality(record.id as Id)
        message.success('质检记录已删除')
        if (list.value.length === 1 && query.pageNum > 1) {
          query.pageNum -= 1
        }
        fetchList()
        fetchSummary()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  fetchList()
  fetchSummary()
  loadRules()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <el-tooltip content="质检按固定五项打分（各 0-20 分）：服务态度、业务准确、沟通规范、情绪控制、信息记录。总分由服务端求和，≥90 优秀、70-89 合格、<70 待改进；一通电话只保留一条有效记录。">
            <el-button type="text" circle aria-label="质检说明">
              <QuestionFilled />
            </el-button>
          </el-tooltip>
        </span>
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">通话记录ID</span>
            <el-input class="xf-w-110" v-model="query.callId" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">分机号</span>
            <el-input class="xf-w-80" v-model="query.extension" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">等级</span>
            <el-select class="xf-w-80"
 v-model="query.level"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in QUALITY_LEVEL_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">质检人</span>
            <el-input class="xf-w-80" v-model="query.inspector" clearable placeholder="全部" />
          </div>
        </template>
        <el-button type="primary" @click="search">
          <Search />
          查询
        </el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button :aria-label="isMobile ? '申诉记录' : undefined" @click="appealsOpen = true">
            <span v-if="!isMobile">申诉记录</span>
            <span v-else>申诉</span>
          </el-button>
          <el-button :aria-label="isMobile ? 'AI 质检' : undefined" @click="autoOpen = true">
            <Lightning />
            <span v-if="!isMobile">AI 质检</span>
          </el-button>
          <!-- 设置入口手机端也要有：评分规则、模型、门槛都靠这个弹窗改 -->
          <el-tooltip :content="isMobile ? '' : '质检设置'">
            <el-button aria-label="质检设置" @click="settingOpen = true">
              <Setting />
            </el-button>
          </el-tooltip>
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建质检' }}
          </el-button>
        </div>
      </div>

      <div class="summary-strip">
        <div class="summary-item">
          <span>累计质检</span>
          <b>{{ summaryLoading ? '…' : summary?.total ?? 0 }}</b>
        </div>
        <div class="summary-item">
          <span>平均总分</span>
          <b>{{ summaryLoading ? '…' : summary?.avgScore ?? 0 }}</b>
        </div>
        <div class="summary-item summary-item--good">
          <span>优秀</span>
          <b>{{ summaryLoading ? '…' : summary?.excellent ?? 0 }}</b>
        </div>
        <div class="summary-item summary-item--warn">
          <span>待改进</span>
          <b>{{ summaryLoading ? '…' : summary?.improve ?? 0 }}</b>
        </div>
        <div class="summary-item summary-item--wide">
          <span>五项均分</span>
          <b class="summary-dims">
            服务 {{ summary?.avgService ?? 0 }} · 业务 {{ summary?.avgBusiness ?? 0 }} · 规范
            {{ summary?.avgStandard ?? 0 }} · 情绪 {{ summary?.avgEmotion ?? 0 }} · 记录
            {{ summary?.avgRecord ?? 0 }}
          </b>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="phone" label="客户号码" width="120">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="extension" label="分机" width="70">
        <template #default="{ row }">
        {{ row.extension || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="总分" width="64">
        <template #default="{ row }">
        <b>{{ row.totalScore ?? '—' }}</b>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="等级" width="84">
        <template #default="{ row }">
        <el-tag :type="xfTagType(levelColor(row.level))">{{ levelLabel(row.level) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="inspector" label="质检人" width="84">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="appeal" @click="openAppealForm(row)">申诉</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="callId" label="通话ID" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="phone" label="客户号码" width="120">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="extension" label="分机" width="70">
        <template #default="{ row }">
        {{ row.extension || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="通话时间" width="150">
        <template #default="{ row }">
        {{ formatTime(row.callTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="总分" width="64">
        <template #default="{ row }">
        <b>{{ row.totalScore ?? '—' }}</b>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="等级" width="84">
        <template #default="{ row }">
        <el-tag :type="xfTagType(levelColor(row.level))">{{ levelLabel(row.level) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="来源" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(sourceColor(row.source))">{{ sourceLabel(row.source) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="inspector" label="质检人" width="84">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="质检时间" width="150">
        <template #default="{ row }">
        {{ formatTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="appeal" @click="openAppealForm(row)">申诉</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建质检</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="onTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">通话 {{ item.callId }}</div>
              <div class="xf-mcard__sub">
                {{ item.phone || '未知号码' }} · 分机 {{ item.extension || '—' }}
              </div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>总分 / 等级</span><b>{{ item.totalScore }} · {{ levelLabel(item.level) }}</b></div>
              <div class="xf-mcard__row"><span>来源</span><b>{{ sourceLabel(item.source) }}</b></div>
              <div class="xf-mcard__row"><span>通话时间</span><b>{{ formatShortTime(item.callTime) }}</b></div>
              <div class="xf-mcard__row"><span>质检人</span><b>{{ item.inspector || '—' }}</b></div>
              <div class="xf-mcard__row"><span>质检时间</span><b>{{ formatShortTime(item.createTime) }}</b></div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="appeal" @click="openAppealForm(item)">申诉</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
      </template>
    </div>

    <QualitySettingDialog v-model:open="settingOpen" @saved="onSettingSaved" />

    <QualityAutoSampleDialog v-model:open="autoOpen" @done="onAutoDone" />

    <QualityAppealsDrawer
      v-model:open="appealsOpen"
      :refresh-key="appealRefreshKey"
      @review="openReview"
    />

    <QualityAppealFormDialog
      v-model:open="appealFormOpen"
      :target="appealTarget"
      @submitted="onAppealSubmitted"
    />

    <QualityAppealReviewDialog
      v-model:open="reviewOpen"
      :record="reviewCurrent"
      @reviewed="onReviewReviewed"
    />

    <QualityFormDialog
      v-model:open="formOpen"
      :editing-id="formEditingId"
      :rules="rules"
      @saved="onFormSaved"
    />
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.summary-strip {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);
}

.summary-item {
  flex: 1 1 150px;
  padding: var(--xf-gap) var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
}

.summary-item span {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.summary-item b {
  font-size: var(--xf-font-lg);
  line-height: 1.2;
  color: var(--xf-text-1);
}

.summary-item--good b {
  color: var(--xf-success);
}

.summary-item--warn b {
  color: var(--xf-warn);
}

.summary-item--wide {
  flex: 2 1 360px;
}

.summary-item--wide .summary-dims {
  font-size: var(--xf-font-sm);
  font-weight: 500;
  color: var(--xf-text-2);
}

.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

@media (max-width: 900px) {
  .summary-item {
    flex: 1 1 calc(50% - 6px);
  }

  .summary-item--wide {
    flex: 1 1 100%;
  }
}
</style>
