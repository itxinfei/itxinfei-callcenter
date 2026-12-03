<script setup lang="ts">
import { computed } from 'vue'
import type { SlaSlot } from '@/apis/sla'
import { useViewport } from '@/composables/useViewport'

/**
 * SLA 半小时趋势图（纯 SVG，无第三方图表库）：
 * 柱子为进队量，折线为服务水平（20s 内接通 / 进队总量），虚线是 80% 行业目标线。
 * 桌面逻辑宽 960、移动端 560，外层允许横向滚动，保证字号不被压缩。
 */
const props = defineProps<{
  slots: SlaSlot[]
}>()

const { isMobile } = useViewport()

/** 服务水平目标线（行业常用的 80s/80%：80% 的进线 20 秒内接起） */
const TARGET = 80

const VIEW_W = computed(() => (isMobile.value ? 560 : 960))
const H = 220
const PAD_L = 44
const PAD_R = 44
const PAD_T = 16
const PAD_B = 28
const INNER_W = computed(() => VIEW_W.value - PAD_L - PAD_R)
const PLOT_H = H - PAD_T - PAD_B
const STEP = computed(() => INNER_W.value / 48)
const BAR_W = computed(() => Math.max(2, STEP.value * 0.6))

const maxTotal = computed(() => {
  const max = props.slots.reduce((m, s) => Math.max(m, s.total || 0), 0)
  return max > 0 ? max : 1
})

function yTotal(value: number) {
  return PAD_T + PLOT_H * (1 - value / maxTotal.value)
}

function yPercent(pct: number) {
  return PAD_T + PLOT_H * (1 - pct / 100)
}

function barX(index: number) {
  return PAD_L + index * STEP.value + (STEP.value - BAR_W.value) / 2
}

/** 折线分段：没进队的槽位服务水平为 null，线在该处断开，避免把空时段画成 0% */
const segments = computed(() => {
  const out: string[] = []
  let current = ''
  props.slots.forEach((slot, index) => {
    if (!slot || slot.total <= 0) {
      if (current) out.push(current)
      current = ''
      return
    }
    const x = PAD_L + index * STEP.value + STEP.value / 2
    const pct = (slot.slaAnswered / slot.total) * 100
    current += `${current ? ' L' : 'M'}${x.toFixed(1)},${yPercent(pct).toFixed(1)}`
  })
  if (current) out.push(current)
  return out
})

const dots = computed(() =>
  props.slots
    .map((slot, index) => {
      if (!slot || slot.total <= 0) return null
      const pct = (slot.slaAnswered / slot.total) * 100
      return { x: PAD_L + index * STEP.value + STEP.value / 2, y: yPercent(pct), slot }
    })
    .filter((d): d is { x: number; y: number; slot: SlaSlot } => d !== null)
)

/** x 轴刻度：桌面每 2 小时一个，移动端每 4 小时一个 */
const ticks = computed(() => {
  const list: { x: number; label: string }[] = []
  const stepHour = isMobile.value ? 4 : 2
  for (let hour = 0; hour < 24; hour += stepHour) {
    const slotIndex = hour * 2
    list.push({
      x: PAD_L + slotIndex * STEP.value,
      label: `${String(hour).padStart(2, '0')}:00`
    })
  }
  return list
})

function tip(slot: SlaSlot) {
  const hh = String(Math.floor(slot.slot / 2)).padStart(2, '0')
  const mm = slot.slot % 2 === 0 ? '00' : '30'
  const endMm = slot.slot % 2 === 0 ? '29' : '59'
  const pct = slot.total > 0 ? ((slot.slaAnswered / slot.total) * 100).toFixed(1) : '—'
  return `${hh}:${mm}–${hh}:${endMm}｜进队 ${slot.total}｜接通 ${slot.answered}｜放弃 ${slot.abandoned}｜服务水平 ${pct}%`
}
</script>

<template>
  <div class="sla-chart">
    <div class="sla-chart__legend">
      <span><i class="sla-chart__bar"></i>进队量</span>
      <span><i class="sla-chart__line"></i>服务水平（20s 内接通占比）</span>
      <span><i class="xf-hairline sla-chart__target"></i>80% 目标</span>
    </div>
    <div class="sla-chart__scroll">
      <svg :width="VIEW_W" :height="H" :viewBox="`0 0 ${VIEW_W} ${H}`" role="img" aria-label="半小时进队与服务水平趋势">
        <!-- 网格：0% / 80% 目标 / 100% -->
        <line
          v-for="grid in [
            { y: yPercent(0), cls: 'sla-chart__grid' },
            { y: yPercent(TARGET), cls: 'sla-chart__grid sla-chart__grid--target' },
            { y: yPercent(100), cls: 'sla-chart__grid sla-chart__grid--soft' }
          ]"
          :key="grid.cls"
          :x1="PAD_L"
          :x2="VIEW_W - PAD_R"
          :y1="grid.y"
          :y2="grid.y"
          :class="grid.cls"
        />
        <text :x="PAD_L - 6" :y="yPercent(100) + 3" class="sla-chart__axis" text-anchor="end">100%</text>
        <text :x="PAD_L - 6" :y="yPercent(TARGET) + 3" class="sla-chart__axis" text-anchor="end">80%</text>
        <text :x="PAD_L - 6" :y="yPercent(0) + 3" class="sla-chart__axis" text-anchor="end">0</text>
        <!-- 左轴峰值：给柱子一个量化参照 -->
        <text :x="VIEW_W - PAD_R" :y="yTotal(maxTotal) - 4" class="sla-chart__axis sla-chart__peak" text-anchor="end">
          峰值 {{ maxTotal }}
        </text>

        <!-- 柱子 -->
        <rect
          v-for="(slot, index) in slots"
          :key="`b-${index}`"
          :x="barX(index)"
          :y="slot.total > 0 ? yTotal(slot.total) : yPercent(0)"
          :width="BAR_W"
          :height="slot.total > 0 ? PLOT_H - (yTotal(slot.total) - PAD_T) : 0"
          rx="2"
          class="sla-chart__bar-rect"
        />

        <!-- 服务水平折线与数据点 -->
        <path
          v-for="(seg, index) in segments"
          :key="`p-${index}`"
          :d="seg"
          class="sla-chart__polyline"
          fill="none"
        />
        <circle v-for="(d, index) in dots" :key="`d-${index}`" :cx="d.x" :cy="d.y" r="1.6" class="sla-chart__dot" />

        <!-- x 轴刻度 -->
        <text
          v-for="t in ticks"
          :key="t.label"
          :x="t.x"
          :y="H - 8"
          class="sla-chart__axis"
          text-anchor="middle"
        >
          {{ t.label }}
        </text>

        <!-- 悬停热区：透明矩形 + title 气泡 -->
        <rect
          v-for="(slot, index) in slots"
          :key="`h-${index}`"
          :x="PAD_L + index * STEP"
          :y="PAD_T"
          :width="STEP"
          :height="PLOT_H"
          class="sla-chart__hit"
        >
          <title>{{ tip(slot) }}</title>
        </rect>
      </svg>
    </div>
  </div>
</template>

<style scoped lang="less">
.sla-chart {
  &__legend {
    display: flex;
    flex-wrap: wrap;
    gap: var(--xf-gap-xs) var(--xf-gap-md);
    margin-bottom: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-2);
  }

  &__legend span {
    display: inline-flex;
    align-items: center;
    gap: var(--xf-gap-2xs);
  }

  &__bar {
    width: 10px;
    height: 10px;
    border-radius: var(--xf-radius-xs);
    background: var(--xf-primary);
  }

  &__line {
    width: 14px;
    height: 2px;
    background: var(--xf-success);
  }

  &__target {
    display: inline-block;
    width: 14px;
    border-top: 2px dashed var(--xf-warn);
  }

  &__scroll {
    overflow-x: auto;
    padding-bottom: var(--xf-gap-2xs);
  }

  &__grid {
    stroke: var(--xf-border);
    stroke-width: 1;

    &--soft {
      stroke: var(--xf-text-3);
      opacity: 0.4;
    }

    &--target {
      stroke: var(--xf-warn);
      stroke-dasharray: 4 3;
    }
  }

  &__bar-rect {
    fill: var(--xf-primary);
    opacity: 0.75;
  }

  &__polyline {
    stroke: var(--xf-success);
    stroke-width: 2;
    stroke-linejoin: round;
  }

  &__dot {
    fill: var(--xf-success);
  }

  &__axis {
    font-size: var(--xf-font-xs);
    fill: var(--xf-text-3);
  }

  &__peak {
    font-weight: 600;
    fill: var(--xf-text-2);
  }

  &__hit {
    fill: transparent;
  }
}
</style>
