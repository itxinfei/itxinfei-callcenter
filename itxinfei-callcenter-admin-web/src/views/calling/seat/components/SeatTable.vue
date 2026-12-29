<script setup lang="ts">
import {
  SEAT_STATUS_OPTIONS,
  SEAT_TYPE_OPTIONS,
  type Seat
} from '@/apis/seat'
import type { Id } from '@/apis/types'
import { SEAT_STATUS_COLOR, enabledTagColor, xfTagType } from '@/consts/status'
import EmptyState from '@/components/EmptyState.vue'
import { useViewport } from '@/composables/useViewport'

const props = defineProps<{
  list: Seat[]
  loading: boolean
  loadError: boolean
  hasFilter: boolean
  emptyText: string
  userNameMap: Record<number, string>
  signingId: Id | null
}>()

const emit = defineEmits<{
  (e: 'edit', row: Seat): void
  (e: 'sign', row: Seat): void
  (e: 'bind-extension', row: Seat): void
  (e: 'bind-user', row: Seat): void
  (e: 'skills', row: Seat): void
  (e: 'credential', row: Seat): void
  (e: 'change-status', row: Seat): void
  (e: 'force-reset', row: Seat): void
  (e: 'remove', row: Seat): void
  (e: 'reload'): void
  (e: 'reset'): void
  (e: 'create'): void
}>()

const { isMobile } = useViewport()

/** 后端状态：0 离线 / 1 空闲 / 2 通话中 / 3 小休 / 4 话后处理 */
function isOnline(record: Seat) {
  return record.status !== undefined && record.status !== null && record.status !== 0
}

/** 列表要显示绑的是哪个登录账号：一次性拉用户表建映射，查不到退回 #ID */
function userLabel(id?: Id | null) {
  if (!id) return ''
  return props.userNameMap[Number(id)] || `#${id}`
}
</script>

<template>
  <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
    <el-table-column prop="seatNo" label="工号">
    </el-table-column>
    <el-table-column prop="name" label="姓名" width="140" show-overflow-tooltip>
      <template #default="{ row }">
        <div class="seat-name">{{ row.name || '—' }}</div>
        <div v-if="row.userId" class="seat-account">账号 {{ userLabel(row.userId) }}</div>
      </template>
    </el-table-column>
    <el-table-column prop="extension" label="分机">
    </el-table-column>
    <el-table-column label="坐席类型">
      <template #default="{ row }">
        {{ SEAT_TYPE_OPTIONS.find((item) => item.value === row.seatType)?.label || '人工坐席' }}
      </template>
    </el-table-column>
    <el-table-column label="状态">
      <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status ?? 0])">
          {{ SEAT_STATUS_OPTIONS.find((item) => item.value === row.status)?.label || '离线' }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column label="启用">
      <template #default="{ row }">
        <el-tag :type="xfTagType(enabledTagColor(row.enabled))">
          {{ row.enabled === false ? '停用' : '启用' }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column label="操作" width="160">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('edit', row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>{{ signingId === row.id ? '处理中…' : '更多' }}</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="sign" @click="emit('sign', row)">
                  {{ isOnline(row) ? '签出' : '签入' }}
                </el-dropdown-item>
                <el-dropdown-item key="bind" @click="emit('bind-extension', row)">绑定分机</el-dropdown-item>
                <el-dropdown-item key="bindUser" @click="emit('bind-user', row)">绑定用户</el-dropdown-item>
                <el-dropdown-item key="skill" @click="emit('skills', row)">技能组</el-dropdown-item>
                <el-dropdown-item v-if="row.extension" key="credential" @click="emit('credential', row)">
                  查看凭据
                </el-dropdown-item>
                <el-dropdown-item key="status" @click="emit('change-status', row)">改状态</el-dropdown-item>
                <el-dropdown-item v-if="row.status === 2" key="forceReset" @click="emit('force-reset', row)">
                  强制复位
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a class="danger-link" @click="emit('remove', row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(true)" prop="seatNo" label="工号">
    </el-table-column>
    <el-table-column v-if="!(true)" prop="name" label="姓名" width="140" show-overflow-tooltip>
      <template #default="{ row }">
        <div class="seat-name">{{ row.name || '—' }}</div>
        <div v-if="row.userId" class="seat-account">账号 {{ userLabel(row.userId) }}</div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(true)" prop="extension" label="分机">
    </el-table-column>
    <el-table-column v-if="!(true)" label="坐席类型">
      <template #default="{ row }">
        {{ SEAT_TYPE_OPTIONS.find((item) => item.value === row.seatType)?.label || '人工坐席' }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(true)" label="状态">
      <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status ?? 0])">
          {{ SEAT_STATUS_OPTIONS.find((item) => item.value === row.status)?.label || '离线' }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!(true)" label="设备注册" width="110">
      <template #default="{ row }">
        <el-tooltip v-if="!row.endpointId" content="先「绑定分机」，后端会写入 pjsip 配置并给出注册密码">
          <span class="seat-device-none">未绑定</span>
        </el-tooltip>
        <el-tag v-else-if="row.registered" :type="xfTagType('green')">已注册</el-tag>
        <el-tooltip v-else content="话机/软电话还没注册：点「查看凭据」拿分机号和密码，在话机或 MicroSIP 里配置后注册">
          <el-tag :type="xfTagType('orange')">未注册</el-tag>
        </el-tooltip>
      </template>
    </el-table-column>
    <el-table-column v-if="!(true)" prop="maxConcurrent" label="最大并发" width="80" align="right">
    </el-table-column>
    <el-table-column v-if="!(true)" label="启用">
      <template #default="{ row }">
        <el-tag :type="xfTagType(enabledTagColor(row.enabled))">
          {{ row.enabled === false ? '停用' : '启用' }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!(true)" label="操作" width="160">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('edit', row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>{{ signingId === row.id ? '处理中…' : '更多' }}</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="sign" @click="emit('sign', row)">
                  {{ isOnline(row) ? '签出' : '签入' }}
                </el-dropdown-item>
                <el-dropdown-item key="bind" @click="emit('bind-extension', row)">绑定分机</el-dropdown-item>
                <el-dropdown-item key="bindUser" @click="emit('bind-user', row)">绑定用户</el-dropdown-item>
                <el-dropdown-item key="skill" @click="emit('skills', row)">技能组</el-dropdown-item>
                <el-dropdown-item v-if="row.extension" key="credential" @click="emit('credential', row)">
                  查看凭据
                </el-dropdown-item>
                <el-dropdown-item key="status" @click="emit('change-status', row)">改状态</el-dropdown-item>
                <el-dropdown-item v-if="row.status === 2" key="forceReset" @click="emit('force-reset', row)">
                  强制复位
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a class="danger-link" @click="emit('remove', row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState :description="emptyText">
        <template #action>
          <el-button v-if="loadError" type="link" @click="emit('reload')">重新加载</el-button>
          <el-button v-else-if="hasFilter" type="link" @click="emit('reset')">清空筛选</el-button>
          <el-button v-else type="link" @click="emit('create')">先建一个</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>
</template>

<style scoped lang="less">
@import './seat-shared.less';

/* 姓名下方一行「绑的哪个登录账号」，不加列也能看见绑定关系 */
.seat-name {
  line-height: 1.4;
}

.seat-account {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
  line-height: 1.4;
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

/* 未绑定不是状态，不给 tag；与已注册/未注册两个状态 tag 区分 */
.seat-device-none {
  color: var(--xf-text-3);
}
</style>
