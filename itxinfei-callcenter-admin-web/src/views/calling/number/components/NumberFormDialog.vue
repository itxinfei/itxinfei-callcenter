<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  NUMBER_TYPE_OPTIONS,
  createNumber,
  updateNumber,
  type CallNumber
} from '@/apis/number'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  record: CallNumber | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

const formLoading = ref(false)
const editingId = computed(() => props.record?.id ?? null)
const form = reactive<CallNumber>({ phone: '', type: 1, area: '', enabled: true })

watch(
  () => props.open,
  (open) => {
    if (!open) return
    // 原页只在新建时清校验态，编辑不清；此处保持该行为
    if (!props.record) resetFieldErrors()
    Object.assign(
      form,
      props.record
        ? {
            phone: props.record.phone,
            type: props.record.type ?? 1,
            area: props.record.area ?? '',
            enabled: props.record.enabled !== false
          }
        : { phone: '', type: 1, area: '', enabled: true }
    )
  }
)

async function submit() {
  if (!form.phone?.trim()) return failField('phone', '号码不能为空')
  resetFieldErrors()
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateNumber({ ...form, id: editingId.value })
    } else {
      await createNumber({ ...form })
    }
    message.success(editingId.value ? '已更新' : '已新增')
    emit('update:open', false)
    emit('saved')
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
  <el-dialog v-model="visible" :title="editingId ? '编辑号码' : '新建号码'" width="640px">
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="号码" required :error="fieldHelp('phone')">
            <el-input v-model="form.phone" placeholder="如 01088886666" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="号码类型">
            <el-select v-model="form.type">
              <el-option
                v-for="(opt, optIdx) in NUMBER_TYPE_OPTIONS"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="归属地">
            <el-input v-model="form.area" placeholder="如 北京" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="启用">
            <el-switch v-model="form.enabled" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>
