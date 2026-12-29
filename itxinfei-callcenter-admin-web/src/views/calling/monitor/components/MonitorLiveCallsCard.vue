<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import type { CallControlCall } from '@/apis/callControl'
import { xfTagType } from '@/consts/status'

const supervisorSeatId = defineModel<string | undefined>('supervisorSeatId')

defineProps<{
  supervisorOptions: { value: string; label: string; userId: string }[]
  activeLiveCalls: CallControlCall[]
  liveError: string
  monitorActing: string
  hangupActingId: string
  isMobile: boolean
  isNarrowTable: boolean
  onSupervisorChange: () => void
  monitorLiveCall: (call: CallControlCall, mode: 'listen' | 'whisper' | 'barge') => void
  forceHangupLive: (call: CallControlCall) => void
  fetchSnapshot: () => void
}>()

function formatClock(value?: string) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function seatLabel(call: CallControlCall) {
  if (call.seatName && call.seatNo) return `${call.seatName} · ${call.seatNo}`
  return call.seatName || call.seatNo || '—'
}

function callStatusText(call: CallControlCall) {
  if (call.status === 'CONSULTING') return call.thirdChannel ? '咨询中' : '呼叫咨询方'
  if (call.status === 'CONFERENCE') return call.thirdChannel ? '会议中' : '呼叫第三方'
  return call.held || call.status === 'HOLD' ? '保持中' : '通话中'
}

/** 咨询/会议期间监听入口先不给，避免 ChanSpy 把坐席从会议里拽出来 */
function canMonitor(call: CallControlCall) {
  return call.status === 'ANSWERED' || call.status === 'HOLD'
}
</script>

<template>
  <div class="xf-card xf-card--solid">
    <div class="toolbar">
      <div>
        <div class="toolbar__title">坐席在途通话</div>
        <div class="muted">监听 / 耳语 / 强插会先振铃主管分机，接听后进入；强插后主管直接加入通话</div>
      </div>
      <div class="supervisor">
        <span class="supervisor__label">主管分机</span>
        <el-select
 v-model="supervisorSeatId"
 class="supervisor__select"
            
 placeholder="选择一台在线分机"
 filterable
 clearable

            @change="onSupervisorChange"
        >
<el-option v-for="(opt, optIdx) in supervisorOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
      </div>
    </div>

    <el-table v-if="!isMobile" :data="activeLiveCalls" row-key="callId" size="small">
<el-table-column v-if="isNarrowTable" label="坐席" width="130">
        <template #default="{ row }">
        {{ seatLabel(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="客户号码" width="110">
        <template #default="{ row }">
        {{ row.target || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.held || row.status === 'HOLD' ? 'orange' : 'blue')">
        {{ callStatusText(row) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="开始" width="100">
        <template #default="{ row }">
        {{ formatClock(row.answeredAt || row.createdAt) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="240">
        <template #default="{ row }">
        <template v-if="canMonitor(row)">
        <el-button
 type="link"
 size="small"
        :loading="monitorActing === `${row.callId}:listen`"
        @click="monitorLiveCall(row, 'listen')"
        >
        监听
        </el-button>
        <el-button
 type="link"
 size="small"
        :loading="monitorActing === `${row.callId}:whisper`"
        @click="monitorLiveCall(row, 'whisper')"
        >
        耳语
        </el-button>
        <el-button
 type="link"
 size="small"
 danger
        :loading="monitorActing === `${row.callId}:barge`"
        @click="monitorLiveCall(row, 'barge')"
        >
        强插
        </el-button>
        <el-button
 type="link"
 size="small"
 danger
        :loading="hangupActingId === row.callId"
        @click="forceHangupLive(row)"
        >
        强挂
        </el-button>
        </template>
        <span v-else class="muted">咨询/会议中不监听</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="坐席" width="150">
        <template #default="{ row }">
        {{ seatLabel(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="extension" label="分机" width="80">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="客户号码">
        <template #default="{ row }">
        {{ row.target || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.held || row.status === 'HOLD' ? 'orange' : 'blue')">
        {{ callStatusText(row) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="开始" width="120">
        <template #default="{ row }">
        {{ formatClock(row.answeredAt || row.createdAt) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="240">
        <template #default="{ row }">
        <template v-if="canMonitor(row)">
        <el-button
 type="link"
 size="small"
        :loading="monitorActing === `${row.callId}:listen`"
        @click="monitorLiveCall(row, 'listen')"
        >
        监听
        </el-button>
        <el-button
 type="link"
 size="small"
        :loading="monitorActing === `${row.callId}:whisper`"
        @click="monitorLiveCall(row, 'whisper')"
        >
        耳语
        </el-button>
        <el-button
 type="link"
 size="small"
 danger
        :loading="monitorActing === `${row.callId}:barge`"
        @click="monitorLiveCall(row, 'barge')"
        >
        强插
        </el-button>
        <el-button
 type="link"
 size="small"
 danger
        :loading="hangupActingId === row.callId"
        @click="forceHangupLive(row)"
        >
        强挂
        </el-button>
        </template>
        <span v-else class="muted">咨询/会议中不监听</span>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState
 compact
        :description="liveError ? '在途通话暂时取不到，点重新加载再试' : '当前没有坐席在通话'"
        >
        <template v-if="liveError" #action>
        <el-button size="small" type="link" @click="fetchSnapshot">重新加载</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>

      <MobileCardList
 v-else
        :items="activeLiveCalls"
        :empty-description="liveError ? '在途通话暂时取不到，点重新加载再试' : '当前没有坐席在通话'"
      >
        <template v-if="liveError" #empty-action>
          <el-button size="small" type="link" @click="fetchSnapshot">重新加载</el-button>
        </template>
        <template #item="{ item }">
          <div class="mono-card">
            <div class="mono-card__head">
              <div class="mono-card__title">{{ seatLabel(item) }}</div>
              <el-tag :type="xfTagType(item.held || item.status === 'HOLD' ? 'orange' : 'blue')">
                {{ callStatusText(item) }}
              </el-tag>
            </div>
            <div class="mono-card__meta">分机 {{ item.extension || '—' }} · 客户 {{ item.target || '—' }}</div>
            <div class="mono-card__meta">开始 {{ formatClock(item.answeredAt || item.createdAt) }}</div>
            <div class="mono-card__actions">
              <template v-if="canMonitor(item)">
                <el-button size="small" @click="monitorLiveCall(item, 'listen')">监听</el-button>
                <el-button size="small" @click="monitorLiveCall(item, 'whisper')">耳语</el-button>
                <el-button size="small" danger @click="monitorLiveCall(item, 'barge')">强插</el-button>
                <el-button size="small" danger :loading="hangupActingId === item.callId" @click="forceHangupLive(item)">
                  强挂
                </el-button>
              </template>
              <span v-else class="muted">咨询/会议中不监听</span>
            </div>
          </div>
        </template>
      </MobileCardList>
  </div>
</template>

<style scoped lang="less">
@import './monitor-shared.less';

.supervisor {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.supervisor__label {
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.supervisor__select {
  width: 240px;
}

@media (max-width: 900px) {
  .supervisor {
    width: 100%;
  }

  .supervisor__select {
    flex: 1 1 0;
    width: 0;
    min-width: 0;
  }
}
</style>
