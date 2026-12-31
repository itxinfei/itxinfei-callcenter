<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  DEFAULT_QUALITY_RULES,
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
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import type { QualityListQuery } from './components/quality-shared'
import QualityFilterBar from './components/QualityFilterBar.vue'
import QualitySummaryStrip from './components/QualitySummaryStrip.vue'
import QualityInspectTable from './components/QualityInspectTable.vue'
import QualityMobileList from './components/QualityMobileList.vue'
import QualitySettingDialog from './components/QualitySettingDialog.vue'
import QualityAutoSampleDialog from './components/QualityAutoSampleDialog.vue'
import QualityAppealsDrawer from './components/QualityAppealsDrawer.vue'
import QualityAppealFormDialog from './components/QualityAppealFormDialog.vue'
import QualityAppealReviewDialog from './components/QualityAppealReviewDialog.vue'
import QualityFormDialog from './components/QualityFormDialog.vue'

const { isMobile } = useViewport()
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
}) as QualityListQuery

/** 十列固定宽合计 1112，视口要 1384 以上才放得下（侧栏 240 + 内边距 32）；1400 以下一律走六列精简版 */
const { isMobile: isNarrowTable } = useViewport(1400)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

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
      <QualityFilterBar
        :query="query"
        :is-mobile="isMobile"
        @search="search"
        @reset="resetQuery"
        @appeals="appealsOpen = true"
        @auto="autoOpen = true"
        @setting="settingOpen = true"
        @create="openCreate"
      />

      <QualitySummaryStrip :summary="summary" :loading="summaryLoading" />

      <QualityInspectTable
        v-if="!isMobile"
        :list="list"
        :loading="loading"
        :is-narrow-table="isNarrowTable"
        :empty-text="emptyText"
        :load-error="loadError"
        :has-filter="hasFilter"
        @edit="openEdit"
        @appeal="openAppealForm"
        @remove="confirmRemove"
        @reload="fetchList"
        @reset="resetQuery"
        @create="openCreate"
      />
      <QualityMobileList
        v-if="isMobile"
        :items="list"
        :loading="loading"
        :empty-description="emptyText"
        @edit="openEdit"
        @appeal="openAppealForm"
        @remove="confirmRemove"
      />

      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="onTableChange"
      />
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
