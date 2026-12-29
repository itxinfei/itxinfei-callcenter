<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import type { RealtimeMonitor } from '@/apis/monitor'
import { XF_STATUS_COLOR, xfTagType } from '@/consts/status'

defineProps<{
  snapshot: RealtimeMonitor
  isMobile: boolean
}>()
</script>

<template>
  <div class="xf-card xf-card--solid">
    <div class="toolbar">
      <div class="toolbar__title">技能组队列</div>
      <span class="muted">成员与暂停来自 queue_members</span>
    </div>
    <el-table v-if="!isMobile" :data="snapshot.queues" row-key="queueName" size="small">
<el-table-column prop="showName" label="技能组">
        </el-table-column>
        <el-table-column prop="queueName" label="物理队列">
        </el-table-column>
        <el-table-column prop="members" label="成员" align="right">
        </el-table-column>
        <el-table-column prop="available" label="可接听" align="right">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.available > 0 ? XF_STATUS_COLOR.active : XF_STATUS_COLOR.error)">
        {{ row.available }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column prop="paused" label="暂停" align="right">
        </el-table-column>
        <template #empty>
        <EmptyState description="还没有技能组队列" />
        </template>
      </el-table>
      <MobileCardList v-else :items="snapshot.queues" empty-description="还没有技能组队列">
        <template #item="{ item }">
          <div class="mono-card">
            <div class="mono-card__head">
              <div class="mono-card__title">{{ item.showName }}</div>
              <el-tag :type="xfTagType(item.available > 0 ? XF_STATUS_COLOR.active : XF_STATUS_COLOR.error)">
                可接听 {{ item.available }}
              </el-tag>
            </div>
            <div class="mono-card__meta">{{ item.queueName }}</div>
            <div class="mono-card__meta">成员 {{ item.members }} / 暂停 {{ item.paused }}</div>
          </div>
        </template>
      </MobileCardList>
  </div>
</template>

<style scoped lang="less">
@import './monitor-shared.less';
</style>
