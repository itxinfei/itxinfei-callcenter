<script setup lang="ts">
import type { CdrRecord } from '@/apis/cdr'

/**
 * 第四屏：最近通话（自定义栅格列表，非 el-table）。
 */
defineProps<{
  rows: CdrRecord[]
  recentOk: boolean
  callTimeLabel: (value?: string | number) => string
  callTypeLabel: (value?: number) => string
  callResultLabel: (record: CdrRecord) => string
  callDuration: (record: CdrRecord) => string
}>()
</script>

<template>
  <section class="xf-card tile">
    <div class="card__head">
      <h3 class="card__title">最近通话</h3>
      <RouterLink to="/calling/cdr" class="card__link">查看全部</RouterLink>
    </div>
    <div v-if="rows.length" class="recent">
      <div class="recent__head">
        <span>时间</span>
        <span>类型</span>
        <span>号码</span>
        <span class="recent__ext">分机</span>
        <span>结果</span>
        <span class="recent__duration">时长</span>
      </div>
      <div v-for="call in rows" :key="call.id" class="recent__row">
        <span class="recent__time">{{ callTimeLabel(call.callTime) }}</span>
        <span class="recent__type">{{ callTypeLabel(call.type) }}</span>
        <span class="recent__phone">{{ call.phone || '—' }}</span>
        <span class="recent__ext">{{ call.extension || '—' }}</span>
        <span class="recent__result">{{ callResultLabel(call) }}</span>
        <span class="recent__duration">{{ callDuration(call) }}</span>
      </div>
    </div>
    <p v-else class="card__empty">
      {{ recentOk ? '今天还没有通话记录' : '最近通话暂时取不到，稍后自动重试' }}
    </p>
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';

.recent {
  display: flex;
  flex-direction: column;
  margin-top: var(--xf-gap);
  min-width: 0;
}

.recent__head,
.recent__row {
  display: grid;
  /* 最后一列留白吸收宽屏余量，数据整体左对齐，不把「时长」甩到屏幕最右 */
  grid-template-columns: 88px 72px 200px 88px 120px 88px minmax(0, 1fr);
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.recent__head {
  position: relative;
  padding-bottom: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.recent__row {
  position: relative;
  padding: var(--xf-gap-xs) 0;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

/* 表头与行分隔用 1px 伪元素，不占内容盒，六列才能和表头逐列对齐 */
.recent__head::after,
.recent__row::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 1px;
  background: var(--xf-border);
}

.recent__row:last-child::after {
  display: none;
}

.recent__time,
.recent__duration {
  font-variant-numeric: tabular-nums;
}

.recent__time {
  color: var(--xf-text-3);
}

.recent__phone {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--xf-text-1);
}

.recent__ext {
  color: var(--xf-text-3);
}

.recent__duration {
  text-align: right;
}

@media (max-width: 900px) {
  .recent__head,
  .recent__row {
    grid-template-columns: 64px 52px minmax(0, 1fr) 88px;
  }

  .recent__ext,
  .recent__duration {
    display: none;
  }
}
</style>
