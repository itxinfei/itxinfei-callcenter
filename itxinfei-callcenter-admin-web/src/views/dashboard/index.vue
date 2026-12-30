<script setup lang="ts">
import { onBeforeUnmount, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { dashboardHero, resetDashboardHero } from '@/composables/useDashboardHero'
import { xfTagType } from '@/consts/status'
import { useDashboardData } from './composables/useDashboardData'
import DashboardOnboarding from './components/DashboardOnboarding.vue'
import DashboardGlance from './components/DashboardGlance.vue'
import DashboardCallMix from './components/DashboardCallMix.vue'
import DashboardSeatStatus from './components/DashboardSeatStatus.vue'
import DashboardTrend from './components/DashboardTrend.vue'
import DashboardSessionPhases from './components/DashboardSessionPhases.vue'
import DashboardQueues from './components/DashboardQueues.vue'
import DashboardResources from './components/DashboardResources.vue'
import DashboardLines from './components/DashboardLines.vue'
import DashboardRecentCalls from './components/DashboardRecentCalls.vue'
import DashboardTenants from './components/DashboardTenants.vue'
import DashboardNotice from './components/DashboardNotice.vue'

const router = useRouter()

/**
 * 页面只做编排：顶栏联动、生命周期、把数据层的结果分发给各区块子组件。
 * 取数口径、派生算法、格式化全在 composables/useDashboardData.ts 与 dashboard-shared.ts。
 */
const {
  loading,
  updatedAt,
  warning,
  narrow,
  calls,
  seatSummary,
  live,
  tenants,
  tenantTotal,
  tenantEnabled,
  resources,
  lines,
  unroutedToday,
  recentCalls,
  aiConfigured,
  sourceOk,
  scopeWord,
  glance,
  callBars,
  splits,
  trend,
  trendPeak,
  seatRows,
  seatTotal,
  phaseGroups,
  phaseTotal,
  longestSession,
  queueRows,
  queueRest,
  queuePaused,
  resourceRows,
  onboardingSteps,
  onboardingDoneCount,
  onboardingDone,
  currentOnboardingStep,
  showOnboarding,
  onboardingReopened,
  load,
  scheduleRefresh,
  stopRefresh,
  syncNarrow,
  formatCount,
  formatRate,
  formatDuration,
  trunkTypeLabel,
  callTypeLabel,
  callResultLabel,
  callTimeLabel,
  callDuration
} = useDashboardData()

/** 顶栏欢迎区只同步更新时间；刷新按钮的转圈由 load 自己控制，页面不遮罩 */
watch(
  updatedAt,
  () => {
    dashboardHero.updatedAt = updatedAt.value
  },
  { immediate: true }
)

onMounted(() => {
  dashboardHero.onRefresh = load
  dashboardHero.onShowOnboarding = () => {
    onboardingReopened.value = true
  }
  load()
  scheduleRefresh()
  window.addEventListener('resize', syncNarrow)
})

onBeforeUnmount(() => {
  stopRefresh()
  window.removeEventListener('resize', syncNarrow)
  resetDashboardHero()
})
</script>
<template>
  <div class="xf-page">
    <div class="xf-spin-box"  v-loading="loading">
      <div class="board">
        <!-- 开通清单：未完成固定首屏一行；六步全绿后自动淡出，可从顶栏「开通进度」回看 -->
        <DashboardOnboarding
          :visible="showOnboarding"
          :steps="onboardingSteps"
          :done-count="onboardingDoneCount"
          :total="onboardingSteps.length"
          :current-key="currentOnboardingStep?.key"
          :current-why="currentOnboardingStep?.why"
          :current-action="currentOnboardingStep?.action"
          :done="onboardingDone"
          @collapse="onboardingReopened = false"
          @go="router.push(currentOnboardingStep.to)"
        />

        <!-- 概览条：六个跨域数字一行读完，点哪块进哪页 -->
        <DashboardGlance :items="glance" :scope-word="scopeWord" />

        <DashboardNotice :warning="warning" :ai-configured="aiConfigured" />

        <!-- 第一屏：今天怎么样 + 现在忙不忙 -->
        <div class="row-charts">
          <DashboardCallMix
            :calls="calls"
            :calls-ok="sourceOk.calls"
            :bars="callBars"
            :splits="splits"
            :format-count="formatCount"
          />
          <DashboardSeatStatus
            :rows="seatRows"
            :total="seatTotal"
            :online="seatSummary.online"
            :monitor-ok="sourceOk.monitor"
            :scope-word="scopeWord"
          />
        </div>

        <!-- 今日 24 小时分布：整宽，柱内分已接听/未接听两段 -->
        <div class="row-trend">
          <DashboardTrend
            :rows="trend"
            :peak="trendPeak"
            :calls-total="calls.total"
            :calls-answered="calls.answered"
            :calls-ok="sourceOk.calls"
            :format-count="formatCount"
          />
        </div>

        <!-- 第二屏：正在发生的事 + 资源水位，三块同一行、同一高度 -->
        <div class="row-live">
          <DashboardSessionPhases
            :groups="phaseGroups"
            :total="phaseTotal"
            :longest="longestSession"
            :monitor-ok="sourceOk.monitor"
            :format-duration="formatDuration"
          />
          <DashboardQueues
            :rows="queueRows"
            :queue-count="live.queues.length"
            :paused="queuePaused"
            :rest="queueRest"
            :monitor-ok="sourceOk.monitor"
          />
          <DashboardResources :rows="resourceRows" />
        </div>

        <!-- 第三屏：线路明细 -->
        <DashboardLines
          :rows="lines"
          :narrow="narrow"
          :trunks-ok="sourceOk.trunks"
          :trunk-enabled="resources.trunkEnabled"
          :trunk-total="resources.trunk"
          :unrouted="unroutedToday"
          :format-rate="formatRate"
          :format-duration="formatDuration"
          :trunk-type-label="trunkTypeLabel"
          :xf-tag-type="xfTagType"
        />

        <!-- 第四屏：最近通话 -->
        <DashboardRecentCalls
          :rows="recentCalls"
          :recent-ok="sourceOk.recent"
          :call-time-label="callTimeLabel"
          :call-type-label="callTypeLabel"
          :call-result-label="callResultLabel"
          :call-duration="callDuration"
        />

        <!-- 第五屏：租户用量（平台视角） -->
        <DashboardTenants
          v-if="tenants.length"
          :rows="tenants"
          :narrow="narrow"
          :tenant-total="tenantTotal"
          :tenant-enabled="tenantEnabled"
          :xf-tag-type="xfTagType"
        />
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
/* 页面统一紧凑口径：卡片内边距 16，区块间距 12，卡片内标题到内容 12 */
.xf-page .xf-card {
  padding: var(--xf-gap-md);
}

.board {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  min-width: 0;
}

/* ---------- 区块布局：容器留在页面，子组件只填内部 ---------- */
.row-charts {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(0, 1fr);
  align-items: stretch;
  gap: var(--xf-gap);
  min-width: 0;
}

.row-trend {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  min-width: 0;
}

.row-live {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-items: stretch;
  gap: var(--xf-gap);
  min-width: 0;
}

@media (max-width: 1100px) {
  .row-charts {
    grid-template-columns: minmax(0, 1fr);
  }

  .row-live {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
