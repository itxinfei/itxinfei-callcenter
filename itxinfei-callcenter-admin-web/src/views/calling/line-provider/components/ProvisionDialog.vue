<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  provisionLine,
  deprovisionLine,
  type LineProvisionResult
} from '@/apis/lineProvider'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  provisionMode: 'create' | 'remove'
  provider: string
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()
const provisionLoading = ref(false)
const provisionForm = reactive<{
  trunkId: number | undefined
  trunkName: string
  lineNumber: string
  connectType: string
  host: string
  port: number | undefined
  authUsername: string
  authPassword: string
  providerRef: string
  dryRun: boolean
}>({
  trunkId: undefined,
  trunkName: '',
  lineNumber: '',
  connectType: 'sip-trunk',
  host: '',
  port: undefined,
  authUsername: '',
  authPassword: '',
  providerRef: '',
  dryRun: true
})
const provisionResult = ref<LineProvisionResult | null>(null)

/** 父页在打开前调用，等价原 openProvision 的复位 */
function reset() {
  provisionResult.value = null
  resetFieldErrors()
  Object.assign(provisionForm, {
    trunkId: undefined,
    trunkName: '',
    lineNumber: '',
    connectType: 'sip-trunk',
    host: '',
    port: undefined,
    authUsername: '',
    authPassword: '',
    providerRef: '',
    dryRun: true
  })
}
defineExpose({ reset })

async function submitProvision() {
  if (props.provisionMode === 'create') {
    if (!provisionForm.trunkName.trim()) return failField('trunkName', '中继名称不能为空')
    if (!provisionForm.host.trim()) return failField('host', '对接地址不能为空')
  } else if (!provisionForm.trunkId && !provisionForm.providerRef.trim()) {
    return failField('providerRef', '回收需要中继ID或供应商引用')
  }
  resetFieldErrors()
  provisionLoading.value = true
  try {
    const payload = {
      provider: props.provider || undefined,
      trunkId: provisionForm.trunkId,
      dryRun: provisionForm.dryRun
    }
    const res =
      props.provisionMode === 'create'
        ? await provisionLine({
            ...payload,
            trunkName: provisionForm.trunkName.trim(),
            lineNumber: provisionForm.lineNumber.trim() || undefined,
            connectType: provisionForm.connectType,
            host: provisionForm.host.trim(),
            port: provisionForm.port,
            authUsername: provisionForm.authUsername.trim() || undefined,
            authPassword: provisionForm.authPassword || undefined
          })
        : await deprovisionLine({
            ...payload,
            providerRef: provisionForm.providerRef.trim() || undefined
          })
    provisionResult.value = res.data ?? null
    if (res.data?.success !== false) {
      message.success(res.data?.message || (props.provisionMode === 'create' ? '已提交开通' : '已提交回收'))
      visible.value = false
    } else {
      message.warning(res.data?.message || '操作未生效')
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    provisionLoading.value = false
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
    :title="provisionMode === 'create' ? '开通线路（默认干跑）' : '回收线路（默认干跑）'"
    width="640px"
  >
    <el-form label-position="top">
      <template v-if="provisionMode === 'create'">
        <el-form-item label="中继名称" required :error="fieldHelp('trunkName')">
          <el-input v-model="provisionForm.trunkName" placeholder="如 移动 SIP 中继" clearable />
        </el-form-item>
        <el-form-item label="对接方式">
          <el-select v-model="provisionForm.connectType">
            <el-option v-for="(opt, optIdx) in [
                { label: 'SIP 中继', value: 'sip-trunk' },
                { label: 'API', value: 'api' }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="对接地址" required :error="fieldHelp('host')">
          <el-input v-model="provisionForm.host" placeholder="host 或 IP" clearable />
        </el-form-item>
        <el-form-item label="端口">
          <el-input-number v-model="provisionForm.port" class="xf-w-160" :min="1" :max="65535" placeholder="可选" />
        </el-form-item>
        <el-form-item label="线路号码">
          <el-input v-model="provisionForm.lineNumber" placeholder="可选" clearable />
        </el-form-item>
        <el-form-item label="认证账号">
          <el-input v-model="provisionForm.authUsername" placeholder="可选" clearable />
        </el-form-item>
        <el-form-item label="认证密码">
          <el-input v-model="provisionForm.authPassword" type="password" show-password placeholder="可选" clearable autocomplete="new-password" />
        </el-form-item>
      </template>
      <template v-else>
        <el-form-item label="中继ID">
          <el-input-number v-model="provisionForm.trunkId" class="xf-w-200" :min="1" placeholder="可选" />
        </el-form-item>
        <el-form-item label="供应商引用" :error="fieldHelp('providerRef')">
          <el-input v-model="provisionForm.providerRef" placeholder="可选" clearable />
        </el-form-item>
      </template>
      <el-form-item label="干跑">
        <el-switch v-model="provisionForm.dryRun" active-text="是" inactive-text="否" />
      </el-form-item>
    </el-form>
    <div
      v-if="provisionResult"
      class="alert"
      :class="provisionResult.success ? 'alert--success' : 'alert--error'"
    >
      {{ provisionResult.success ? '成功' : '失败' }} · {{ provisionResult.message }}
      <template v-if="provisionResult.providerRef"> · 引用 {{ provisionResult.providerRef }}</template>
      <template v-if="provisionResult.simulated">（模拟结果）</template>
    </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="provisionLoading" @click="submitProvision">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './line-provider-shared.less';
</style>
