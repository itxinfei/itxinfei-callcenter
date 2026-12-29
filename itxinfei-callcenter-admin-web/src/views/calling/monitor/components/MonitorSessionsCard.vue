<script setup lang="ts">
import { Refresh } from '@element-plus/icons-vue'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import type { RealtimeMonitor, RealtimeSession } from '@/apis/monitor'
import { xfTagType } from '@/consts/status'
import { phaseLabel } from '@/consts/realtime'

defineProps<{
  loading: boolean
  snapshot: RealtimeMonitor
  isMobile: boolean
  isNarrowTable: boolean
  actingChannel: string | null
  hangup: (row: RealtimeSession) => void
  fetchSnapshot: () => void
}>()

function formatSeconds(seconds?: number) {
  const total = Math.max(0, Math.round(seconds || 0))
  const hour = Math.floor(total / 3600)
  const minute = Math.floor((total % 3600) / 60)
  const second = String(total % 60).padStart(2, '0')
  return hour > 0 ? `${hour}:${minute.toString().padStart(2, '0')}:${second}` : `${minute}:${second}`
}
</script>

<template>
  <div class="xf-card xf-card--solid">
    <div class="toolbar">
      <div>
        <div class="toolbar__title">AI 实时会话</div>
        <div class="muted">快照时间 {{ snapshot.generatedAt || '—' }} · 每 10 秒轮询</div>
      </div>
      <el-button :loading="loading" @click="fetchSnapshot()">
        <Refresh />
        刷新
      </el-button>
    </div>

    <el-table v-if="!isMobile" :data="snapshot.sessions" v-loading="loading" row-key="channel" size="small">
<el-table-column v-if="isNarrowTable" prop="channel" label="通道" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="智能体" width="100">
        <template #default="{ row }">
        {{ row.agentId || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="阶段" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType('blue')">{{ phaseLabel(row.phase) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="startedAt" label="开始" width="110">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="已持续" width="90">
        <template #default="{ row }">
        {{ formatSeconds(row.durationSeconds) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="80">
        <template #default="{ row }">
        <a
 class="danger-link"
        :class="{ disabled: actingChannel === row.channel }"
        @click="actingChannel ? undefined : hangup(row)"
        >
        挂断
        </a>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="channel" label="通道" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="智能体">
        <template #default="{ row }">
        {{ row.agentId || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="model" label="模型" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="阶段">
        <template #default="{ row }">
        <el-tag :type="xfTagType('blue')">{{ phaseLabel(row.phase) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="startedAt" label="开始">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="已持续">
        <template #default="{ row }">
        {{ formatSeconds(row.durationSeconds) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="lastUserText" label="用户最后一句话" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="80">
        <template #default="{ row }">
        <a
 class="danger-link"
        :class="{ disabled: actingChannel === row.channel }"
        @click="actingChannel ? undefined : hangup(row)"
        >
        挂断
        </a>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState compact description="当前没有 AI 实时会话；来电接通后会在这里出现" />
        </template>
      </el-table>

      <MobileCardList
 v-else
        :items="snapshot.sessions"
        :loading="loading"
 empty-description="当前没有 AI 实时会话"
      >
        <template #item="{ item }">
          <div class="mono-card">
            <div class="mono-card__head">
              <div class="mono-card__title">智能体 {{ item.agentId || '—' }}</div>
              <el-tag :type="xfTagType('blue')">{{ phaseLabel(item.phase) }}</el-tag>
            </div>
            <div class="mono-card__meta">{{ item.model || '未知模型' }}</div>
            <div class="mono-card__meta">通道 {{ item.channel }}</div>
            <div class="mono-card__meta">
              开始 {{ item.startedAt || '—' }} · 已持续 {{ formatSeconds(item.durationSeconds) }}
            </div>
            <div class="mono-card__text">{{ item.lastUserText || '用户尚未说话' }}</div>
            <div class="mono-card__actions">
              <el-button size="small" danger :loading="actingChannel === item.channel" @click="hangup(item)">
                挂断
              </el-button>
            </div>
          </div>
        </template>
      </MobileCardList>
  </div>
</template>

<style scoped lang="less">
@import './monitor-shared.less';

.danger-link {
  color: var(--xf-danger);
}

.danger-link.disabled {
  color: var(--xf-text-3);
  cursor: not-allowed;
}
</style>
