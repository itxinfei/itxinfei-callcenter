<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { bindSeatUser, unbindSeatUser, type Seat } from '@/apis/seat'
import type { Id } from '@/apis/types'
import { pageUsers } from '@/apis/systemUser'
import { confirmAction } from '@/utils/confirm'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  seat: Seat | null
  userNameMap: Record<number, string>
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const bindLoading = ref(false)
const bindUserId = ref<number | undefined>(undefined)
const userOptions = ref<{ label: string; value: number }[]>([])

/** 列表要显示绑的是哪个登录账号：一次性拉用户表建映射，查不到退回 #ID */
function userLabel(id?: Id | null) {
  if (!id) return ''
  return props.userNameMap[Number(id)] || `#${id}`
}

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

watch(
  () => props.open,
  (open) => {
    if (!open) return
    bindUserId.value = props.seat?.userId == null ? undefined : Number(props.seat.userId)
    searchUsers('')
  }
)

async function submitBindUser() {
  const seat = props.seat
  const seatId = seat?.id
  const userId = bindUserId.value
  if (!seatId) return
  if (!userId) {
    message.warning('请选择要绑定的系统用户')
    return
  }
  bindLoading.value = true
  try {
    await bindSeatUser(seatId, userId)
    message.success(`坐席 ${seat.seatNo} 已绑定账号 ${userLabel(userId)}`)
    emit('update:open', false)
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    bindLoading.value = false
  }
}

function confirmUnbindUser() {
  const seat = props.seat
  const seatId = seat?.id
  if (!seatId) return
  confirmAction({
    title: '解除账号绑定',
    content: `确认解除「${seat.seatNo} ${seat.name}」与账号 ${userLabel(seat.userId)} 的绑定？`,
    okText: '解除',
    onOk: async () => {
      try {
        await unbindSeatUser(seatId)
        message.success(`已解除坐席 ${seat.seatNo} 的账号绑定`)
        emit('update:open', false)
        emit('saved')
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="visible" width="480px" title="绑定系统用户">
    <p class="tip">坐席：{{ seat?.seatNo }} {{ seat?.name }}</p>
    <p class="tip">绑定的账号用于监听票据申请与工单认领归属判断；换绑不会影响分机等其他配置。</p>
    <el-form label-position="top">
      <el-form-item label="系统用户">
        <el-select
          v-model="bindUserId"
          filterable
          clearable
          placeholder="选登录账号"
          :remote-method="searchUsers"
          @focus="searchUsers('')"
        >
          <el-option
            v-for="(opt, optIdx) in userOptions"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>
    </el-form>
    <template v-if="seat?.userId">
      <p class="tip">当前绑定：{{ userLabel(seat?.userId) }}</p>
      <el-button danger size="small" @click="confirmUnbindUser">解除绑定</el-button>
    </template>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="bindLoading" @click="submitBindUser">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './seat-shared.less';
</style>
