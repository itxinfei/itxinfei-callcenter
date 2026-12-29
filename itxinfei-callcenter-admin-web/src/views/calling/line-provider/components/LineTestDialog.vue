<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  testLineProvider,
  LINE_TEST_MODE_OPTIONS,
  type LineProviderTestResult
} from '@/apis/lineProvider'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  provider: string
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const { reset: resetFieldErrors } = useFieldErrors()
const testLoading = ref(false)
const testForm = reactive<{ mode: string; phone: string; did: string; dryRun: boolean }>({
  mode: 'connectivity',
  phone: '',
  did: '',
  dryRun: true
})
const testResult = ref<LineProviderTestResult | null>(null)

/** 父页在打开前调用，等价原 openTest 的复位 */
function reset() {
  testResult.value = null
  resetFieldErrors()
  testForm.mode = 'connectivity'
  testForm.phone = ''
  testForm.did = ''
  testForm.dryRun = true
}
defineExpose({ reset })

async function submitTest() {
  testLoading.value = true
  try {
    const res = await testLineProvider({
      provider: props.provider || undefined,
      mode: testForm.mode,
      phone: testForm.phone.trim() || undefined,
      did: testForm.did.trim() || undefined,
      dryRun: testForm.dryRun
    })
    testResult.value = res.data ?? null
    if (testResult.value?.success !== false) {
      message.success(testResult.value?.message || '测试通过')
      visible.value = false
    } else {
      message.error(testResult.value?.message || '测试未通过')
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    testLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="visible" title="线路测试（默认干跑）" width="480px">
    <el-form label-position="top">
      <el-form-item label="测试模式">
        <el-select v-model="testForm.mode">
          <el-option v-for="(opt, optIdx) in LINE_TEST_MODE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="被叫号码">
        <el-input v-model="testForm.phone" placeholder="可选" clearable />
      </el-form-item>
      <el-form-item label="DID">
        <el-input v-model="testForm.did" placeholder="可选" clearable />
      </el-form-item>
      <el-form-item label="干跑">
        <el-switch v-model="testForm.dryRun" active-text="是" inactive-text="否" inline-prompt />
      </el-form-item>
    </el-form>
    <div v-if="testResult" class="alert" :class="testResult.success ? 'alert--success' : 'alert--error'">
      {{ testResult.success ? '通过' : '未通过' }} · {{ testResult.message }}
      <template v-if="testResult.simulated">（模拟结果）</template>
    </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="testLoading" @click="submitTest">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './line-provider-shared.less';
</style>
