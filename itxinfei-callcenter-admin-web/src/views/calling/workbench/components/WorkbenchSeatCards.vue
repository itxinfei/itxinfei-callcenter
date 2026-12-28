<script setup lang="ts">
import MobileCardList from '@/components/MobileCardList.vue'
import type { CallControlCall } from '@/apis/callControl'
import type { WorkbenchSeat } from '@/apis/seatWorkbench'
import { SEAT_STATUS_COLOR, xfTagType } from '@/consts/status'
import { formatSeconds, pct } from './format'
import type { TransferMode } from './types'

defineProps<{
  seats: WorkbenchSeat[]
  loading: boolean
  actingId: string | number | null
  liveCalls: Record<string, CallControlCall | undefined>
  liveStatus: (seat: WorkbenchSeat) => string | undefined
  liveStatusColor: (seat: WorkbenchSeat) => string | undefined
  seatStatusLabel: (seat: WorkbenchSeat) => string
  canOpenAssistant: (seat: WorkbenchSeat) => boolean
}>()

const emit = defineEmits<{
  act: [seat: WorkbenchSeat, action: 'in' | 'out' | 'resume']
  'act-call': [seat: WorkbenchSeat, action: 'hold' | 'unhold' | 'hangup']
  'act-special': [seat: WorkbenchSeat, action: 'complete' | 'cancel' | 'end']
  'open-dial': [seat: WorkbenchSeat]
  'open-pop': [seatId: string | number]
  'open-transfer': [seat: WorkbenchSeat, mode: TransferMode]
  'open-assistant': [seat: WorkbenchSeat]
}>()
</script>

<template>
  <MobileCardList :items="seats" :loading="loading" empty-description="还没有坐席">
    <template #item="{ item }">
          <div class="seat-card">
            <div class="seat-card__head">
              <div class="seat-card__title">{{ item.name }} · {{ item.seatNo }}</div>
              <el-tag :type="xfTagType(liveStatusColor(item) ?? SEAT_STATUS_COLOR[item.status] ?? 'default')">
                {{ seatStatusLabel(item) }}
              </el-tag>
            </div>
            <div class="seat-card__meta">分机 {{ item.extension || '未绑定' }}</div>
            <div class="seat-card__meta">技能组：{{ item.queues?.length ? item.queues.join('、') : '未加入' }}</div>
            <div class="seat-card__meta">
              今日 {{ item.todayCalls }} 通 / 接听 {{ item.todayAnswered }} / {{ pct(item.todayAnswerRate) }} / {{ formatSeconds(item.todayTalkSeconds) }}
            </div>
            <div class="seat-card__actions">
              <el-button
                v-if="canOpenAssistant(item)"
                size="small"
                type="primary"
                plain
                @click="emit('open-assistant', item)"
              >
                AI 助手
              </el-button>
              <el-button
                v-if="item.status === 0"
                size="small"
                type="primary"
                :disabled="!item.extension"
                :loading="actingId === item.id"
                @click="emit('act', item, 'in')"
              >
                签入
              </el-button>
              <template v-else-if="item.status === 1">
                <el-button
                  size="small"
                  :loading="actingId === item.id"
                  @click="emit('act', item, 'out')"
                >
                  签出
                </el-button>
                <el-button size="small" :disabled="!item.extension" @click="emit('open-dial', item)">拨号</el-button>
              </template>
              <template v-else-if="item.status === 3 || item.status === 4">
                <el-button
                  size="small"
                  :loading="actingId === item.id"
                  @click="emit('act', item, 'resume')"
                >
                  恢复空闲
                </el-button>
                <el-button
                  size="small"
                  danger
                  :loading="actingId === item.id"
                  @click="emit('act', item, 'out')"
                >
                  签出
                </el-button>
              </template>
              <template v-else-if="item.status === 2">
                <template v-if="liveStatus(item) === 'CONSULTING'">
                  <el-button size="small" type="primary" :disabled="!liveCalls[String(item.id)]?.thirdJoined" :loading="actingId === item.id" @click="emit('act-special', item, 'complete')">完成咨询</el-button>
                  <el-button size="small" danger :loading="actingId === item.id" @click="emit('act-call', item, 'hangup')">挂断</el-button>
                </template>
                <template v-else-if="liveStatus(item) === 'CONFERENCE'">
                  <el-button size="small" type="primary" :loading="actingId === item.id" @click="emit('act-special', item, 'end')">结束会议</el-button>
                  <el-button size="small" danger :loading="actingId === item.id" @click="emit('act-call', item, 'hangup')">挂断</el-button>
                </template>
                <template v-else>
                  <el-button
                    size="small"
                    danger
                    :loading="actingId === item.id"
                    @click="emit('act-call', item, 'hangup')"
                  >
                    挂断
                  </el-button>
                </template>
              </template>
              <el-dropdown trigger="click" placement="bottom-end">
                <el-button size="small">更多</el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item v-if="item.extension" key="profile" @click="emit('open-pop', item.id)">资料</el-dropdown-item>
                    <template v-if="item.status === 2">
                      <el-dropdown-item v-if="liveStatus(item) !== 'CONSULTING'" key="hold" @click="emit('act-call', item, liveCalls[String(item.id)]?.held ? 'unhold' : 'hold')">
                        {{ liveCalls[String(item.id)]?.held ? '恢复' : '保持' }}
                      </el-dropdown-item>
                      <el-dropdown-item v-if="liveStatus(item) !== 'CONSULTING'" key="transfer" @click="emit('open-transfer', item, 'blind')">转接</el-dropdown-item>
                      <el-dropdown-item v-if="liveStatus(item) !== 'CONSULTING'" key="consult" @click="emit('open-transfer', item, 'consult')">咨询转</el-dropdown-item>
                      <el-dropdown-item v-if="liveStatus(item) !== 'CONSULTING'" key="conference" @click="emit('open-transfer', item, 'conference')">三方会议</el-dropdown-item>
                      <el-dropdown-item v-if="liveStatus(item) === 'CONSULTING'" key="cancelConsult" @click="emit('act-special', item, 'cancel')">取消咨询</el-dropdown-item>
                    </template>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </div>
        </template>
      </MobileCardList>
</template>

<style scoped lang="less">
@import './workbench-seat.less';
</style>
