<script setup lang="ts">
import type { SystemUser } from '@/apis/systemUser'
import { deleteBlockedReason } from './user-shared'

const props = defineProps<{
  row: SystemUser
  currentLoginId: string
  mobile?: boolean
}>()

const emit = defineEmits<{
  (e: 'edit', row: SystemUser): void
  (e: 'resetPassword', row: SystemUser): void
  (e: 'toggle', row: SystemUser): void
  (e: 'remove', row: SystemUser): void
}>()

/** 内置超管或当前登录账号的删除拦截文案，空串表示可删（与原页一致） */
function blockedReason() {
  return deleteBlockedReason(props.row, props.currentLoginId)
}
</script>

<template>
  <div :class="mobile ? 'user-card__actions' : 'action-cell'">
    <a v-permission="'SYSTEM_USER_UPDATE'" @click="emit('edit', row)">编辑</a>
    <el-dropdown :trigger="mobile ? 'click' : 'hover'" :placement="mobile ? 'top-end' : undefined">
      <a @click.prevent>更多</a>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item v-permission="'SYSTEM_USER_RESETPASSWORD'" key="reset" @click="emit('resetPassword', row)">
            重置密码
          </el-dropdown-item>
          <el-dropdown-item v-permission="'SYSTEM_USER_ENABLE'" key="toggle" @click="emit('toggle', row)">
            {{ row.activationStatus === false ? '启用' : '停用' }}
          </el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
    <el-tooltip v-if="blockedReason()" :content="blockedReason()">
      <span v-permission="'SYSTEM_USER_DELETE'" class="danger-link action-disabled" aria-disabled="true">删除</span>
    </el-tooltip>
    <a v-else v-permission="'SYSTEM_USER_DELETE'" class="danger-link" @click="emit('remove', row)">删除</a>
  </div>
</template>

<style scoped lang="less">
@import './user-shared.less';
</style>
