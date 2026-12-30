<script setup lang="ts">
import type { QualitySummary } from '@/apis/quality'

defineProps<{
  summary: QualitySummary | null
  loading: boolean
}>()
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
        服务 {{ summary?.avgService ?? 0 }} · 业务 {{ summary?.avgBusiness ?? 0 }} · 规范
        {{ summary?.avgStandard ?? 0 }} · 情绪 {{ summary?.avgEmotion ?? 0 }} · 记录
        {{ summary?.avgRecord ?? 0 }}
      </b>
    </div>
  </div>
</template>

<style scoped lang="less">
@import './quality-list.less';
</style>
