<script setup lang="ts">
import { computed } from 'vue'
import type { QualitySummary } from '@/apis/quality'

const props = defineProps<{
  summary: QualitySummary | null
  loading: boolean
}>()

/** 五项均分拆成小项展示：原来一长串「服务 11.5 · 业务 8 · …」混在同一行黑字里，扫读困难 */
const dims = computed(() => {
  const s = props.summary
  return [
    { label: '服务', value: s?.avgService ?? 0 },
    { label: '业务', value: s?.avgBusiness ?? 0 },
    { label: '规范', value: s?.avgStandard ?? 0 },
    { label: '情绪', value: s?.avgEmotion ?? 0 },
    { label: '记录', value: s?.avgRecord ?? 0 }
  ]
})
</script>

<template>
  <div class="summary-strip">
    <div class="summary-item">
      <span>累计质检</span>
      <b>{{ loading ? '…' : summary?.total ?? 0 }}</b>
    </div>
    <div class="summary-item">
      <span>平均总分</span>
      <b>{{ loading ? '…' : summary?.avgScore ?? 0 }}</b>
    </div>
    <div class="summary-item summary-item--good">
      <span>优秀</span>
      <b>{{ loading ? '…' : summary?.excellent ?? 0 }}</b>
    </div>
    <div class="summary-item summary-item--warn">
      <span>待改进</span>
      <b>{{ loading ? '…' : summary?.improve ?? 0 }}</b>
    </div>
    <div class="summary-item summary-item--wide">
      <span>五项均分</span>
      <b class="summary-dims">
        <span v-for="dim in dims" :key="dim.label" class="summary-dims__item">
          <span class="summary-dims__label">{{ dim.label }}</span>
          {{ dim.value }}
        </span>
      </b>
    </div>
  </div>
</template>

<style scoped lang="less">
@import './quality-list.less';
</style>
