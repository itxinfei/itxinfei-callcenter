<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  TRUNK_CONNECT_OPTIONS,
  TRUNK_TRANSPORT_OPTIONS,
  TRUNK_TYPE_OPTIONS,
  createTrunk,
  updateTrunk,
  type CallTrunk
} from '@/apis/trunk'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  record: CallTrunk | null
  isMobile: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

/** 新建时的默认值：与后端新增口径保持一致 */
const DEFAULT_FORM: CallTrunk = {
  name: '',
  trunkType: 3,
  connectType: 1,
  host: '',
  port: 5060,
  transport: 'udp',
  lineNumber: '',
  authUsername: '',
  authPassword: '',
  fromUser: '',
  fromDomain: '',
  prefix: '',
  addZero: false,
  maxContacts: 1,
  waitAnswerSeconds: 30,
  description: '',
  enabled: true
}

const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const originalConnectType = ref<number | null>(null)
const form = reactive<CallTrunk>({ ...DEFAULT_FORM })

const isAuthMode = computed(() => form.connectType === 2)
const canOutbound = computed(() => form.trunkType === 2 || form.trunkType === 3)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    editingId.value = props.record?.id ?? null
    originalConnectType.value = props.record ? (props.record.connectType ?? 1) : null
    const record = props.record
    Object.assign(form, record ? {
      name: record.name,
      trunkType: record.trunkType ?? 3,
      connectType: record.connectType ?? 1,
      host: record.host,
      port: record.port ?? 5060,
      transport: record.transport ?? 'udp',
      lineNumber: record.lineNumber ?? '',
      authUsername: record.authUsername ?? '',
      // 密码只写不读，编辑时留空沿用原密码
      authPassword: '',
      fromUser: record.fromUser ?? '',
      fromDomain: record.fromDomain ?? '',
      prefix: record.prefix ?? '',
      addZero: record.addZero === true,
      maxContacts: record.maxContacts ?? 1,
      waitAnswerSeconds: record.waitAnswerSeconds ?? 30,
      description: record.description ?? '',
      enabled: record.enabled !== false
    } : DEFAULT_FORM)
  }
)

function validateHost(): boolean {
  const host = form.host.trim()
  if (!host) {
    failField('host', '对端地址不能为空')
    return false
  }
  const ipv4 = /^((25[0-5]|2[0-4]\d|1\d{2}|[1-9]?\d)\.){3}(25[0-5]|2[0-4]\d|1\d{2}|[1-9]?\d)$/
  if (form.connectType === 1) {
    const cidr = /^((25[0-5]|2[0-4]\d|1\d{2}|[1-9]?\d)\.){3}(25[0-5]|2[0-4]\d|1\d{2}|[1-9]?\d)\/(3[0-2]|[12]?\d)$/
    if (!ipv4.test(host) && !cidr.test(host)) {
      failField('host', 'IP 对接的对端地址必须填 IPv4 或 IPv4/CIDR')
      return false
    }
    if (canOutbound.value && host.includes('/')) {
      failField('host', '需要外呼的线路不能用 CIDR 网段，请填具体对端 IP')
      return false
    }
    return true
  }
  if (host.includes('/')) {
    failField('host', '账号认证的对端地址不能是 CIDR')
    return false
  }
  return true
}

async function submit() {
  resetFieldErrors()
  if (!form.name.trim()) return failField('name', '线路名称不能为空')
  if (!validateHost()) return
  if (!form.port || form.port < 1 || form.port > 65535) {
    return failField('port', '端口需在 1-65535 之间')
  }
  if (isAuthMode.value) {
    if (!form.authUsername?.trim()) return failField('authUsername', '账号认证方式必须填写认证账号')
    if (!editingId.value || originalConnectType.value !== 2) {
      if (!form.authPassword) return failField('authPassword', '新增账号认证线路必须填写认证密码')
    }
  }

  formLoading.value = true
  try {
    if (editingId.value) {
      await updateTrunk({ ...form, id: editingId.value })
    } else {
      await createTrunk({ ...form })
    }
    message.success(editingId.value ? '已更新并同步到 Asterisk' : '已新增并同步到 Asterisk')
    emit('update:open', false)
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const formVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value),
})
</script>

<template>
  <el-drawer
    v-model="formVisible"
    :title="editingId ? '编辑线路' : '新建线路'"
    :size="isMobile ? '100%' : 720"
    destroy-on-close
  >
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item
            label="线路名称"
            required
            :error="fieldHelp('name')"
          >
            <el-input v-model="form.name" placeholder="如 电信主线路" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="用途">
            <el-select v-model="form.trunkType">
              <el-option v-for="(opt, optIdx) in TRUNK_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="对接方式">
            <el-select v-model="form.connectType">
              <el-option v-for="(opt, optIdx) in TRUNK_CONNECT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item
            :label="isAuthMode ? '对端地址（IP 或域名）' : '对端地址（IPv4 或 CIDR）'"
            required
            :error="fieldHelp('host')"
          >
            <el-input v-model="form.host" placeholder="如 202.96.1.10 或 sip.example.com" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item
            label="端口"
            :error="fieldHelp('port')"
          >
            <el-input-number v-model="form.port" class="xf-w-full" :min="1" :max="65535" :precision="0" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="传输协议">
            <el-select v-model="form.transport">
              <el-option v-for="(opt, optIdx) in TRUNK_TRANSPORT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="线路号码">
            <el-input v-model="form.lineNumber" placeholder="如 4008001234" />
            <div class="form-hint">写入 endpoint.callerid，用作外呼显示号码</div>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="被叫号码前缀">
            <el-input v-model="form.prefix" placeholder="如 0，没有可留空" />
            <div class="form-hint">外呼时自动加在号码前</div>
          </el-form-item>
        </el-col>

        <el-col v-if="isAuthMode" :span="12">
          <el-form-item
            label="认证账号"
            required
            :error="fieldHelp('authUsername')"
          >
            <el-input v-model="form.authUsername" placeholder="对端分配的 SIP 账号" />
          </el-form-item>
        </el-col>
        <el-col v-if="isAuthMode" :span="12">
          <el-form-item
            label="认证密码"
            :required="!editingId"
            :error="fieldHelp('authPassword')"
          >
            <el-input v-model="form.authPassword" type="password" show-password placeholder="新增必填" autocomplete="new-password" />
            <div class="form-hint">编辑时留空表示沿用原密码</div>
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="出局 From 用户">
            <el-input v-model="form.fromUser" placeholder="可选" />
            <div class="form-hint">留空由对端决定</div>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="出局 From 域">
            <el-input v-model="form.fromDomain" placeholder="可选" />
            <div class="form-hint">留空使用对端地址</div>
          </el-form-item>
        </el-col>

        <el-col :span="6">
          <el-form-item label="外地号码补 0">
            <el-switch v-model="form.addZero" />
          </el-form-item>
        </el-col>
        <el-col v-if="isAuthMode" :span="6">
          <el-form-item label="最大注册数">
            <el-input-number v-model="form.maxContacts" class="xf-w-full" :min="1" :max="10" :precision="0" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="等待接听（秒）">
            <el-input-number v-model="form.waitAnswerSeconds" class="xf-w-full" :min="5" :max="120" :precision="0" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="启用">
            <el-switch v-model="form.enabled" />
          </el-form-item>
        </el-col>

        <el-col :span="24">
          <el-form-item label="描述">
            <el-input v-model="form.description" type="textarea" :rows="2" placeholder="运营商、合同或对接人信息" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <div class="xf-drawer-footer">
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formLoading" @click="submit">保存并下发</el-button>
      </div>
    </template>
  </el-drawer>
</template>
