<script setup lang="ts">
import { ref } from 'vue'
import type { QualitySample, QualitySampleItem } from '@/apis/quality'
import QualitySampleListPane from './components/QualitySampleListPane.vue'
import QualitySampleFormDialog from './components/QualitySampleFormDialog.vue'
import QualitySampleDetailDialog from './components/QualitySampleDetailDialog.vue'
import QualitySampleReviewDialog from './components/QualitySampleReviewDialog.vue'

const listPaneRef = ref<InstanceType<typeof QualitySampleListPane> | null>(null)

/* ── 新建抽检任务：只登记，执行走列表里的「执行」按钮 ── */
const formVisible = ref(false)

function openCreate() {
  formVisible.value = true
}

/** 新建成功后回第一页 */
function reloadList() {
  listPaneRef.value?.reload()
}

/* ── 抽检明细 ── */
const detailVisible = ref(false)
const currentSample = ref<QualitySample | null>(null)
const detailRef = ref<InstanceType<typeof QualitySampleDetailDialog> | null>(null)

function openDetail(record: QualitySample) {
  currentSample.value = record
  detailVisible.value = true
}

/** 复核提交后原地刷新明细（不跳回第一页） */
function refreshDetail() {
  detailRef.value?.reload()
}

/* ── 人工复核：五维改分 + 复核人 + 意见 ── */
const reviewVisible = ref(false)
const reviewingItem = ref<QualitySampleItem | null>(null)

function openReview(item: QualitySampleItem) {
  reviewingItem.value = item
  reviewVisible.value = true
}
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <QualitySampleListPane ref="listPaneRef" @create="openCreate" @detail="openDetail" />
    </div>

    <QualitySampleFormDialog v-model:open="formVisible" @created="reloadList" />

    <QualitySampleDetailDialog
      ref="detailRef"
      v-model:open="detailVisible"
      :sample="currentSample"
      @review="openReview"
    />

    <QualitySampleReviewDialog
      v-model:open="reviewVisible"
      :item="reviewingItem"
      @submitted="refreshDetail"
    />
  </div>
</template>
