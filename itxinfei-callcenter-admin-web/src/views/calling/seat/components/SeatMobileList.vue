<script setup lang="ts">
import { SEAT_STATUS_OPTIONS, SEAT_TYPE_OPTIONS, type Seat } from '@/apis/seat'
import type { Id } from '@/apis/types'
import { SEAT_STATUS_COLOR, enabledTagColor, xfTagType } from '@/consts/status'
import MobileCardList from '@/components/MobileCardList.vue'

const props = defineProps<{
  items: Seat[]
  loading: boolean
  emptyText: string
  userNameMap: Record<number, string>
}>()

const emit = defineEmits<{
  (e: 'edit', item: Seat): void
  (e: 'sign', item: Seat): void
  (e: 'bind-extension', item: Seat): void
  (e: 'bind-user', item: Seat): void
  (e: 'skills', item: Seat): void
  (e: 'credential', item: Seat): void
  (e: 'change-status', item: Seat): void
  (e: 'force-reset', item: Seat): void
  (e: 'remove', item: Seat): void
  (e: 'reload'): void
  (e: 'reset'): void
  (e: 'create'): void
}>()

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
  <MobileCardList :items="items" :loading="loading" :empty-description="emptyText">
    <template #item="{ item }">
      <div class="xf-mcard__head">
        <div>
          <div class="xf-mcard__title">{{ item.name }}</div>
          <div class="xf-mcard__sub">工号 {{ item.seatNo }} · 分机 {{ item.extension || '—' }}</div>
        </div>
        <el-space direction="vertical" align="end" :size="4">
          <el-tag :type="xfTagType(SEAT_STATUS_COLOR[item.status ?? 0])">
            {{ SEAT_STATUS_OPTIONS.find((opt) => opt.value === item.status)?.label || '离线' }}
          </el-tag>
          <el-tag :type="xfTagType(enabledTagColor(item.enabled))">
            {{ item.enabled === false ? '停用' : '启用' }}
          </el-tag>
        </el-space>
      </div>
      <div class="xf-mcard__rows">
        <div class="xf-mcard__row">
          <label>类型</label>
          <span>{{ SEAT_TYPE_OPTIONS.find((opt) => opt.value === item.seatType)?.label || '人工坐席' }}</span>
        </div>
        <div class="xf-mcard__row">
          <label>并发</label>
          <span>{{ item.maxConcurrent ?? 0 }}</span>
        </div>
        <div class="xf-mcard__row xf-mcard__row--full">
          <label>SIP</label>
          <span>{{ item.endpointId || '—' }}</span>
        </div>
        <div class="xf-mcard__row xf-mcard__row--full">
          <label>账号</label>
          <span>{{ item.userId ? userLabel(item.userId) : '—' }}</span>
        </div>
      </div>
      <div class="xf-mcard__actions">
        <a @click="emit('edit', item)">编辑</a>
        <a @click="emit('sign', item)">{{ isOnline(item) ? '签出' : '签入' }}</a>
        <el-dropdown trigger="click" placement="top-end">
          <a @click.prevent>更多</a>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item key="bind" @click="emit('bind-extension', item)">绑定分机</el-dropdown-item>
              <el-dropdown-item key="bindUser" @click="emit('bind-user', item)">绑定用户</el-dropdown-item>
              <el-dropdown-item key="skill" @click="emit('skills', item)">技能组</el-dropdown-item>
              <el-dropdown-item v-if="item.extension" key="cred" @click="emit('credential', item)">查看凭据</el-dropdown-item>
              <el-dropdown-item key="status" @click="emit('change-status', item)">改状态</el-dropdown-item>
              <el-dropdown-item v-if="item.status === 2" key="forceReset" @click="emit('force-reset', item)">
                强制复位
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <a class="danger-link" @click="emit('remove', item)">删除</a>
      </div>
    </template>
  </MobileCardList>
</template>

<style scoped lang="less">
@import './seat-shared.less';
</style>
