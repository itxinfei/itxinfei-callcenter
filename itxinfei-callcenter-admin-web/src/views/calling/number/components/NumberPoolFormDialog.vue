<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  NUMBER_POOL_TYPE_OPTIONS,
  createNumberPool,
  updateNumberPool,
  type NumberPool
} from '@/apis/number'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  record: NumberPool | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

const formLoading = ref(false)
const editingId = computed(() => props.record?.id ?? null)
const form = reactive<NumberPool>({ name: '', type: 1, description: '', enabled: true })

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    Object.assign(
      form,
      props.record
        ? {
            name: props.record.name,
            type: props.record.type ?? 1,
            description: props.record.description ?? '',
            enabled: props.record.enabled !== false
          }
        : { name: '', type: 1, description: '', enabled: true }
    )
  }
)

async function submit() {
  if (!form.name?.trim()) return failField('name', '号码池名称不能为空')
  resetFieldErrors()
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateNumberPool({ ...form, id: editingId.value })
    } else {
      await createNumberPool({ ...form })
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
  <el-dialog v-model="visible" :title="editingId ? '编辑号码池' : '新建号码池'" width="640px">
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="号码池名称" required :error="fieldHelp('name')">
            <el-input v-model="form.name" placeholder="如 北京外呼主叫池" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="取号策略">
            <el-select v-model="form.type">
              <el-option
                v-for="(opt, optIdx) in NUMBER_POOL_TYPE_OPTIONS"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="描述">
            <el-input type="textarea" v-model="form.description" :rows="2" />
          </el-form-item>
        </el-col>
        <el-col :span="24">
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
