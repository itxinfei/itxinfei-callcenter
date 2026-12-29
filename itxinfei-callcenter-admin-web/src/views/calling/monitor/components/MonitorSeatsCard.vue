<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import type { RealtimeMonitor } from '@/apis/monitor'
import type { WorkbenchSeat } from '@/apis/seatWorkbench'
import { SEAT_STATUS_COLOR, xfTagType } from '@/consts/status'

defineProps<{
  snapshot: RealtimeMonitor
  isMobile: boolean
  isNarrowTable: boolean
}>()

function seatQueues(seat: WorkbenchSeat) {
  return seat.queues?.length ? seat.queues.join('、') : '未加入'
}
</script>

<template>
  <div class="xf-card xf-card--solid">
    <div class="toolbar">
      <div class="toolbar__title">坐席在岗</div>
      <span class="muted">状态来自库内坐席表，话务量为今日口径</span>
    </div>
    <el-table v-if="!isMobile" :data="snapshot.seats" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="seatNo" label="工号" width="80">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="name" label="姓名" width="110">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="extension" label="分机" width="70">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status] ?? 'default')">{{ row.statusName }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="todayCalls" label="今日通话" width="90" align="right">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="seatNo" label="工号">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="姓名">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="extension" label="分机">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status] ?? 'default')">{{ row.statusName }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="技能组" show-overflow-tooltip>
        <template #default="{ row }">
        <span :class="{ muted: !row.queues?.length }">{{ seatQueues(row) }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="todayCalls" label="今日通话" align="right">
        </el-table-column>
        <el-table-column v-else label="接通率" align="right">
        <template #default="{ row }">
        {{ row.todayAnswerRate }}%
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="还没有坐席" />
        </template>
      </el-table>
      <MobileCardList v-else :items="snapshot.seats" empty-description="还没有坐席">
        <template #item="{ item }">
          <div class="mono-card">
            <div class="mono-card__head">
              <div class="mono-card__title">{{ item.name }} · {{ item.seatNo }}</div>
              <el-tag :type="xfTagType(SEAT_STATUS_COLOR[item.status] ?? 'default')">{{ item.statusName }}</el-tag>
            </div>
            <div class="mono-card__meta">分机 {{ item.extension || '未绑定' }} · {{ seatQueues(item) }}</div>
            <div class="mono-card__meta">
              今日 {{ item.todayCalls }} 通 · 接通率 {{ item.todayAnswerRate }}%
            </div>
          </div>
        </template>
      </MobileCardList>
  </div>
</template>

<style scoped lang="less">
@import './monitor-shared.less';
</style>
