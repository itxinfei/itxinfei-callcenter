<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import type { CallControlCall } from '@/apis/callControl'
import type { WorkbenchSeat } from '@/apis/seatWorkbench'
import { SEAT_STATUS_COLOR, xfTagType } from '@/consts/status'
import { formatSeconds, pct } from './format'
import type { TransferMode } from './types'

defineProps<{
  seats: WorkbenchSeat[]
  loading: boolean
  /** 1200 以下内容区不到 960，十一列塞不下，收窄列 */
  narrow: boolean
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
  <el-table :data="seats" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="narrow" prop="seatNo" label="工号" width="76">
        </el-table-column>
        <el-table-column v-if="narrow" prop="name" label="姓名" width="120">
        </el-table-column>
        <el-table-column v-if="narrow" prop="extension" label="分机" width="60">
        </el-table-column>
        <el-table-column v-if="narrow" label="状态" width="76">
        <template #default="{ row }">
        <div class="seat-status">
        <el-tag :type="xfTagType(liveStatusColor(row) ?? SEAT_STATUS_COLOR[row.status] ?? 'default')">
        {{ seatStatusLabel(row) }}
        </el-tag>
        <el-button
 v-if="canOpenAssistant(row)"
 type="link"
 size="small"
 class="seat-status__ai"
        @click="emit('open-assistant', row)"
        >
 AI 助手
        </el-button>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="narrow" label="技能组" width="100" show-overflow-tooltip>
        <template #default="{ row }">
        <span v-if="row.queues?.length">{{ row.queues.join('、') }}</span>
        <span v-else class="muted">未加入技能组</span>
        </template>
        </el-table-column>
        <el-table-column v-if="narrow" label="通话时长" width="90" align="right">
        </el-table-column>
        <el-table-column v-if="narrow" label="操作" width="180">
        <template #default="{ row }">
        <div class="action-cell">
        <el-button
 v-if="row.status === 0"
 type="link"
 size="small"
        :disabled="!row.extension"
        :loading="actingId === row.id"
        @click="emit('act', row, 'in')"
        >
        签入
        </el-button>
        <template v-else-if="row.status === 1">
        <el-button
 type="link"
 size="small"
        :loading="actingId === row.id"
        @click="emit('act', row, 'out')"
        >
        签出
        </el-button>
        <el-button
 type="link"
 size="small"
        :disabled="!row.extension"
        @click="emit('open-dial', row)"
        >
        拨号
        </el-button>
        </template>
        <template v-else-if="row.status === 3 || row.status === 4">
        <el-button
 type="link"
 size="small"
        :loading="actingId === row.id"
        @click="emit('act', row, 'resume')"
        >
        恢复空闲
        </el-button>
        <el-button
 type="link"
 size="small"
 danger
        :loading="actingId === row.id"
        @click="emit('act', row, 'out')"
        >
        签出
        </el-button>
        </template>
        <template v-else-if="row.status === 2">
        <template v-if="liveStatus(row) === 'CONSULTING'">
        <el-button type="link" size="small" :disabled="!liveCalls[String(row.id)]?.thirdJoined" :loading="actingId === row.id" @click="emit('act-special', row, 'complete')">
        完成咨询
        </el-button>
        <el-button type="link" size="small" danger :loading="actingId === row.id" @click="emit('act-call', row, 'hangup')">
        挂断
        </el-button>
        </template>
        <template v-else-if="liveStatus(row) === 'CONFERENCE'">
        <el-button type="link" size="small" :loading="actingId === row.id" @click="emit('act-special', row, 'end')">
        结束会议
        </el-button>
        <el-button type="link" size="small" danger :loading="actingId === row.id" @click="emit('act-call', row, 'hangup')">
        挂断
        </el-button>
        </template>
        <template v-else>
        <el-button
 type="link"
 size="small"
 danger
        :loading="actingId === row.id"
        @click="emit('act-call', row, 'hangup')"
        >
        挂断
        </el-button>
        </template>
        </template>
        <el-dropdown trigger="click" placement="bottom-end">
        <el-button type="link" size="small">更多</el-button>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-if="row.extension" key="profile" @click="emit('open-pop', row.id)">资料</el-dropdown-item>
        <template v-if="row.status === 2">
        <el-dropdown-item v-if="liveStatus(row) !== 'CONSULTING'" key="hold" @click="emit('act-call', row, liveCalls[String(row.id)]?.held ? 'unhold' : 'hold')">
        {{ liveCalls[String(row.id)]?.held ? '恢复' : '保持' }}
        </el-dropdown-item>
        <el-dropdown-item v-if="liveStatus(row) !== 'CONSULTING'" key="transfer" @click="emit('open-transfer', row, 'blind')">转接</el-dropdown-item>
        <el-dropdown-item v-if="liveStatus(row) !== 'CONSULTING'" key="consult" @click="emit('open-transfer', row, 'consult')">咨询转</el-dropdown-item>
        <el-dropdown-item v-if="liveStatus(row) !== 'CONSULTING'" key="conference" @click="emit('open-transfer', row, 'conference')">三方会议</el-dropdown-item>
        <el-dropdown-item v-if="liveStatus(row) === 'CONSULTING'" key="cancelConsult" @click="emit('act-special', row, 'cancel')">取消咨询</el-dropdown-item>
        </template>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" prop="seatNo" label="工号" width="80">
        </el-table-column>
        <el-table-column v-if="!(narrow)" prop="name" label="姓名" width="112">
        </el-table-column>
        <el-table-column v-if="!(narrow)" prop="extension" label="分机" width="72">
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="状态" width="90">
        <template #default="{ row }">
        <div class="seat-status">
        <el-tag :type="xfTagType(liveStatusColor(row) ?? SEAT_STATUS_COLOR[row.status] ?? 'default')">
        {{ seatStatusLabel(row) }}
        </el-tag>
        <el-button
 v-if="canOpenAssistant(row)"
 type="link"
 size="small"
 class="seat-status__ai"
        @click="emit('open-assistant', row)"
        >
 AI 助手
        </el-button>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="设备注册" width="100">
        <template #default="{ row }">
        <el-tag v-if="!row.extension" :type="xfTagType('default')">无分机</el-tag>
        <el-tag v-else-if="row.registered" :type="xfTagType('green')">已注册</el-tag>
        <el-tag v-else :type="xfTagType('red')">未注册</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="技能组" width="116" show-overflow-tooltip>
        <template #default="{ row }">
        <span v-if="row.queues?.length">{{ row.queues.join('、') }}</span>
        <span v-else class="muted">未加入技能组</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="今日数据" width="172">
        <template #default="{ row }">
        <div>已接 {{ row.todayAnswered ?? 0 }} / {{ row.todayCalls ?? 0 }}</div>
        <div class="muted">接通率 {{ pct(row.todayAnswerRate) }} · 通话 {{ formatSeconds(row.todayTalkSeconds) }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="操作" width="192">
        <template #default="{ row }">
        <div class="action-cell">
        <el-button
 v-if="row.status === 0"
 type="link"
 size="small"
        :disabled="!row.extension"
        :loading="actingId === row.id"
        @click="emit('act', row, 'in')"
        >
        签入
        </el-button>
        <template v-else-if="row.status === 1">
        <el-button
 type="link"
 size="small"
        :loading="actingId === row.id"
        @click="emit('act', row, 'out')"
        >
        签出
        </el-button>
        <el-button
 type="link"
 size="small"
        :disabled="!row.extension"
        @click="emit('open-dial', row)"
        >
        拨号
        </el-button>
        </template>
        <template v-else-if="row.status === 3 || row.status === 4">
        <el-button
 type="link"
 size="small"
        :loading="actingId === row.id"
        @click="emit('act', row, 'resume')"
        >
        恢复空闲
        </el-button>
        <el-button
 type="link"
 size="small"
 danger
        :loading="actingId === row.id"
        @click="emit('act', row, 'out')"
        >
        签出
        </el-button>
        </template>
        <template v-else-if="row.status === 2">
        <template v-if="liveStatus(row) === 'CONSULTING'">
        <el-button type="link" size="small" :disabled="!liveCalls[String(row.id)]?.thirdJoined" :loading="actingId === row.id" @click="emit('act-special', row, 'complete')">
        完成咨询
        </el-button>
        <el-button type="link" size="small" danger :loading="actingId === row.id" @click="emit('act-call', row, 'hangup')">
        挂断
        </el-button>
        </template>
        <template v-else-if="liveStatus(row) === 'CONFERENCE'">
        <el-button type="link" size="small" :loading="actingId === row.id" @click="emit('act-special', row, 'end')">
        结束会议
        </el-button>
        <el-button type="link" size="small" danger :loading="actingId === row.id" @click="emit('act-call', row, 'hangup')">
        挂断
        </el-button>
        </template>
        <template v-else>
        <el-button
 type="link"
 size="small"
 danger
        :loading="actingId === row.id"
        @click="emit('act-call', row, 'hangup')"
        >
        挂断
        </el-button>
        </template>
        </template>
        <el-dropdown trigger="click" placement="bottom-end">
        <el-button type="link" size="small">更多</el-button>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-if="row.extension" key="profile" @click="emit('open-pop', row.id)">资料</el-dropdown-item>
        <template v-if="row.status === 2">
        <el-dropdown-item v-if="liveStatus(row) !== 'CONSULTING'" key="hold" @click="emit('act-call', row, liveCalls[String(row.id)]?.held ? 'unhold' : 'hold')">
        {{ liveCalls[String(row.id)]?.held ? '恢复' : '保持' }}
        </el-dropdown-item>
        <el-dropdown-item v-if="liveStatus(row) !== 'CONSULTING'" key="transfer" @click="emit('open-transfer', row, 'blind')">转接</el-dropdown-item>
        <el-dropdown-item v-if="liveStatus(row) !== 'CONSULTING'" key="consult" @click="emit('open-transfer', row, 'consult')">咨询转</el-dropdown-item>
        <el-dropdown-item v-if="liveStatus(row) !== 'CONSULTING'" key="conference" @click="emit('open-transfer', row, 'conference')">三方会议</el-dropdown-item>
        <el-dropdown-item v-if="liveStatus(row) === 'CONSULTING'" key="cancelConsult" @click="emit('act-special', row, 'cancel')">取消咨询</el-dropdown-item>
        </template>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="还没有坐席，先在「坐席与技能」新建坐席并绑定分机，签入后这里才有状态" />
        </template>
      </el-table>
</template>

<style scoped lang="less">
@import './workbench-seat.less';

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}
</style>
