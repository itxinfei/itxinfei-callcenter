<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  createSeat,
  SEAT_TYPE_OPTIONS,
  unbindSeatUser,
  updateSeat,
  type Seat
} from '@/apis/seat'
import type { Id } from '@/apis/types'
import { pageUsers } from '@/apis/systemUser'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  record: Seat | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (
    e: 'saved',
    payload: { id: Id | null; extensionChanged: boolean; extension: string; seatNo: string; name: string }
  ): void
}>()

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

const formLoading = ref(false)
const editingId = computed(() => props.record?.id ?? null)
const editingExtension = computed(() => props.record?.extension ?? '')
/** 编辑前的关联用户，用来判断这次是不是把绑定清掉了 */
const editingUserId = computed(() => props.record?.userId)
const form = reactive<Seat>({
  seatNo: '',
  name: '',
  extension: '',
  seatType: 1,
  maxConcurrent: 1,
  enabled: true
})

/** 关联系统用户下拉：坐席和登录账号是两层数据，绑上才能校验工单认领归属 */
const userOptions = ref<{ label: string; value: number }[]>([])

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
    resetFieldErrors()
    Object.assign(
      form,
      props.record
        ? {
            seatNo: props.record.seatNo,
            name: props.record.name,
            extension: props.record.extension ?? '',
            seatType: props.record.seatType ?? 1,
            maxConcurrent: props.record.maxConcurrent ?? 1,
            enabled: props.record.enabled !== false
          }
        : {
            seatNo: '',
            name: '',
            extension: '',
            seatType: 1,
            maxConcurrent: 1,
            enabled: true
          }
    )
    searchUsers('')
  }
)

async function submitForm() {
  if (!form.seatNo?.trim()) return failField('seatNo', '工号不能为空')
  if (!form.name?.trim()) return failField('name', '姓名不能为空')
  resetFieldErrors()
  formLoading.value = true
  try {
    const previousExtension = editingExtension.value
    if (editingId.value) {
      await updateSeat({ ...form, id: editingId.value })
      // 编辑接口把 null 当"不修改"，清空关联用户只能靠解绑接口
      if (editingUserId.value && !form.userId) {
        await unbindSeatUser(editingId.value)
      }
    } else {
      await createSeat({ ...form })
    }
    message.success(editingId.value ? `已更新坐席 ${form.seatNo}` : `已新增坐席 ${form.seatNo}`)
    emit('update:open', false)
    emit('saved', {
      id: editingId.value,
      extensionChanged: Boolean(
        editingId.value && previousExtension && previousExtension !== (form.extension ?? '')
      ),
      extension: form.extension ?? '',
      seatNo: form.seatNo,
      name: form.name
    })
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="visible" :title="editingId ? '编辑坐席' : '新建坐席'" width="640px">
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="工号" required :error="fieldHelp('seatNo')">
            <el-input v-model="form.seatNo" placeholder="唯一，如 A001" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="姓名" required :error="fieldHelp('name')">
            <el-input v-model="form.name" placeholder="坐席姓名" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="坐席类型">
            <el-select v-model="form.seatType">
              <el-option
                v-for="(opt, optIdx) in SEAT_TYPE_OPTIONS"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="分机号">
            <el-input v-model="form.extension" placeholder="对应 Asterisk 分机" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="最大并发">
            <el-input-number class="xf-w-full" v-model="form.maxConcurrent" :min="1" :max="10" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="启用">
            <el-switch v-model="form.enabled" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="关联系统用户">
            <el-select
              v-model="form.userId"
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
        </el-col>
      </el-row>
      <p class="tip">关联系统用户用于工单"派给组"后的认领校验：账号绑了坐席、坐席在组里，才算组内成员；没绑账号的坐席不受校验。</p>
      <p class="tip">保存后会同步写入 Asterisk 的 ps_aors / ps_auths / ps_endpoints，分机号只能是 2-16 位数字。非默认租户会自动生成 t{租户编码}_分机号 的 SIP 账号，避免租户间分机冲突。</p>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './seat-shared.less';
</style>
