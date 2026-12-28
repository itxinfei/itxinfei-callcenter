<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import type { WorkbenchQueue } from '@/apis/seatWorkbench'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'

defineProps<{ queues: WorkbenchQueue[] }>()

const { isMobile } = useViewport()
</script>

<template>
  <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="toolbar__title">技能组队列</div>
        <span class="muted">成员与无停状态来自 Asterisk realtime 的 queue_members</span>
      </div>
      <el-table v-if="!isMobile" :data="queues" row-key="queueName" size="small" class="xf-table-scroll xf-table-scroll--x700">
<el-table-column prop="showName" label="技能组">
        </el-table-column>
        <el-table-column prop="queueName" label="物理队列">
        </el-table-column>
        <el-table-column prop="members" label="成员" align="right">
        </el-table-column>
        <el-table-column prop="available" label="可接听" align="right">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.available > 0 ? 'green' : 'red')">{{ row.available }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column prop="paused" label="无停" align="right">
        </el-table-column>
        <template #empty>
        <EmptyState description="还没有技能组队列，先在「坐席与技能」配好技能组，Asterisk 才会报队列状态" />
        </template>
      </el-table>
      <div v-else class="queue-list">
        <EmptyState v-if="!queues.length" description="还没有技能组队列" />
        <div v-for="row in queues" :key="row.queueName" class="queue-card">
          <div class="seat-card__head">
            <div class="seat-card__title">{{ row.showName }}</div>
            <el-tag :type="xfTagType(row.available > 0 ? 'green' : 'red')">可接听 {{ row.available }}</el-tag>
          </div>
          <div class="seat-card__meta">{{ row.queueName }}</div>
          <div class="seat-card__meta">成员 {{ row.members }} / 无停 {{ row.paused }}</div>
        </div>
      </div>
    </div>
</template>

<style scoped lang="less">
@import './workbench-seat.less';

.toolbar__title {
  font-weight: 600;
}

.queue-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
}

.queue-card {
  padding: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
}
</style>
