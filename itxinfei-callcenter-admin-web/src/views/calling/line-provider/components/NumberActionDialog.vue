<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  reserveLineNumber,
  releaseLineNumber,
  type LineNumberInfo,
  type LineNumberResult
} from '@/apis/lineProvider'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  numberMode: 'reserve' | 'release'
  provider: string
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'submitted'): void
}>()

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()
const numberLoading = ref(false)
const numberForm = reactive<{ number: string; region: string; numberType: string; providerRef: string; dryRun: boolean }>({
  number: '',
  region: '',
  numberType: '',
  providerRef: '',
  dryRun: true
})
const numberResult = ref<LineNumberResult | null>(null)

/** 父页在打开前调用，等价原 openNumber 的复位 */
function reset(record?: LineNumberInfo) {
  numberResult.value = null
  resetFieldErrors()
  numberForm.number = record?.number ?? ''
  numberForm.region = record?.region ?? ''
  numberForm.numberType = record?.numberType ?? ''
  numberForm.providerRef = record?.providerRef ?? ''
  numberForm.dryRun = true
}
defineExpose({ reset })

async function submitNumber() {
  if (!numberForm.number.trim()) return failField('number', '号码不能为空')
  if (props.numberMode === 'release' && !numberForm.providerRef.trim()) {
    return failField('providerRef', '释放需要供应商引用')
  }
  resetFieldErrors()
  numberLoading.value = true
  try {
    const payload = {
      provider: props.provider || undefined,
      number: numberForm.number.trim(),
      dryRun: numberForm.dryRun
    }
    const res =
      props.numberMode === 'reserve'
        ? await reserveLineNumber({
            ...payload,
            region: numberForm.region.trim() || undefined,
            numberType: numberForm.numberType.trim() || undefined
          })
        : await releaseLineNumber({
            ...payload,
            providerRef: numberForm.providerRef.trim()
          })
    numberResult.value = res.data ?? null
    if (res.data?.success !== false) {
      emit('submitted')
      message.success(res.data?.message || (props.numberMode === 'reserve' ? '已预留号码' : '已释放号码'))
      visible.value = false
    } else {
      message.warning(res.data?.message || '操作未生效')
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    numberLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="numberMode === 'reserve' ? '预留号码（默认干跑）' : '释放号码（默认干跑）'"
    width="480px"
  >
    <el-form label-position="top">
      <el-form-item label="号码" required :error="fieldHelp('number')">
        <el-input v-model="numberForm.number" placeholder="如 95xxx" clearable />
      </el-form-item>
      <template v-if="numberMode === 'reserve'">
        <el-form-item label="地区">
          <el-input v-model="numberForm.region" placeholder="可选" clearable />
        </el-form-item>
        <el-form-item label="号码类型">
          <el-input v-model="numberForm.numberType" placeholder="可选" clearable />
        </el-form-item>
      </template>
      <div v-else class="xf-field">
        <span class="xf-field__label">供应商引用</span>
        <el-input v-model="numberForm.providerRef" placeholder="释放需要供应商引用" clearable />
        <span v-if="fieldStatus('providerRef')" class="xf-field__help">{{ fieldHelp('providerRef') }}</span>
      </div>
      <el-form-item label="干跑">
        <el-switch v-model="numberForm.dryRun" active-text="是" inactive-text="否" />
      </el-form-item>
    </el-form>
    <div
      v-if="numberResult"
      class="alert"
      :class="numberResult.success === false ? 'alert--error' : 'alert--success'"
    >
      {{ numberResult.message }}
      <template v-if="numberResult.simulated">（模拟结果）</template>
    </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="numberLoading" @click="submitNumber">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './line-provider-shared.less';
</style>
