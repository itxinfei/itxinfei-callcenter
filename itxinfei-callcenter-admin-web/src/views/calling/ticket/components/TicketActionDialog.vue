<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  assignGroupTicket,
  assignTicket,
  cancelTicket,
  closeTicket,
  handleTicket,
  type Ticket
} from '@/apis/ticket'
import { listSkillGroups } from '@/apis/skill'
import { pageUsers } from '@/apis/systemUser'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import type { ActionMode } from './ticket-shared'

const props = defineProps<{
  open: boolean
  mode: ActionMode
  ticket: Ticket | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'submitted'): void
}>()

const { fail, reset: resetFieldErrors, help } = useFieldErrors()

const actionSaving = ref(false)
const actionRemark = ref('')
const actionAssignee = ref<number | undefined>(undefined)
/* 派单目标：派人还是派给组。已经指派到人的单子只能改派人，不允许再挂组 */
const assignMode = ref<'user' | 'group'>('user')
const actionGroup = ref<number | undefined>(undefined)
const userOptions = ref<{ label: string; value: number }[]>([])
const groupOptions = ref<{ label: string; value: number }[]>([])

async function searchUsers(keyword: string) {
  try {
    const res = await pageUsers({ nickName: keyword || undefined, pageSize: 20 })
    userOptions.value = (res.data?.list ?? []).map((user) => ({
      label: user.nickName || user.loginId,
      value: Number(user.id)
    }))
  } catch {
    userOptions.value = []
  }
}

async function loadGroups() {
  try {
    const res = await listSkillGroups()
    groupOptions.value = (res.data ?? []).map((group) => ({
      label: group.name,
      value: Number(group.id)
    }))
  } catch {
    groupOptions.value = []
  }
}

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    actionRemark.value = ''
    actionAssignee.value = props.ticket?.assignee
    actionGroup.value = props.ticket?.assigneeGroup
    assignMode.value = props.ticket?.assignee ? 'user' : props.ticket?.assigneeGroup ? 'group' : 'user'
    if (props.mode === 'assign') {
      searchUsers('')
      loadGroups()
    }
  }
)

const actionTitleMap: Record<ActionMode, string> = {
  assign: '派单',
  handle: '登记处理',
  close: '关闭工单',
  cancel: '作废工单'
}

async function submitAction() {
  if (!props.ticket) return
  const id = props.ticket.id
  actionSaving.value = true
  try {
    if (props.mode === 'assign') {
      if (assignMode.value === 'user') {
        if (!actionAssignee.value) return fail('assignee', '请选择处理人')
        await assignTicket(id, actionAssignee.value)
      } else {
        if (!actionGroup.value) return fail('group', '请选择处理组')
        await assignGroupTicket(id, actionGroup.value)
      }
    } else if (props.mode === 'close') {
      if (!actionRemark.value.trim()) return fail('remark', '关闭必须写处理结果')
      await closeTicket(id, actionRemark.value.trim())
    } else if (props.mode === 'cancel') {
      await cancelTicket(id, actionRemark.value.trim() || undefined)
    } else {
      await handleTicket(id, actionRemark.value.trim())
    }
    message.success(
      props.mode === 'assign'
        ? assignMode.value === 'user'
          ? '工单已派给处理人'
          : '工单已派给技能组'
        : props.mode === 'close'
          ? '工单已关闭'
          : props.mode === 'cancel'
            ? '工单已作废'
            : '处理进展已登记'
    )
    emit('update:open', false)
    emit('submitted')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actionSaving.value = false
  }
}

const actionVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog width="480px" v-model="actionVisible" :title="actionTitleMap[mode]">
    <el-form label-position="top">
      <el-form-item v-if="mode === 'assign'" label="派给">
        <el-radio-group v-model="assignMode" :disabled="!!ticket?.assignee">
          <el-radio value="user">派给人</el-radio>
          <el-radio value="group">派给组（组内谁都能认领）</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item
        v-if="mode === 'assign' && assignMode === 'user'"
        label="处理人"
        required
        :error="help('assignee')"
      >
        <el-select
          v-model="actionAssignee"
          filterable
          placeholder="输入姓名搜索"
          :remote-method="searchUsers"
        >
          <el-option v-for="(opt, optIdx) in userOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item
        v-if="mode === 'assign' && assignMode === 'group'"
        label="处理组"
        required
        :error="help('group')"
      >
        <el-select v-model="actionGroup" placeholder="选择技能组">
          <el-option v-for="(opt, optIdx) in groupOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item
        v-if="mode !== 'assign'"
        :label="mode === 'close' ? '处理结果' : '处理进展'"
        :required="mode === 'close'"
        :error="help('remark')"
      >
        <el-input type="textarea" v-model="actionRemark" :rows="3" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="actionVisible = false">取消</el-button>
      <el-button type="primary" :loading="actionSaving" @click="submitAction">actionOkText</el-button>
    </template>
  </el-dialog>
</template>
