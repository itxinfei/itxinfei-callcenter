<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  createAgent,
  getAgent,
  listAgentVoices,
  updateAgent,
  type AgentModelOption,
  type AgentPayload,
  type AgentRow,
  type AgentVoiceOption
} from '@/apis/agent'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

/* 弹层统一 open + update:open；保存成功后通知父页刷新列表 */
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ saved: [] }>()

const props = defineProps<{
  isMobile: boolean
  models: AgentModelOption[]
}>()

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

defineExpose({ openCreate, openEdit })

const formLoading = ref(false)
const editingId = ref<string | null>(null)
const modelParamsText = ref('')
const voices = ref<AgentVoiceOption[]>([])

const voiceOptions = computed(() =>
  voices.value
    .filter((item) => item.voiceId)
    .map((item) => ({
      label: item.name,
      value: item.voiceId as string
    }))
)

const form = reactive({
  name: '',
  provider: '',
  modelId: '',
  description: '',
  voice: undefined as string | undefined,
  greeting: '',
  instructions: '',
  turnDetectionThreshold: 0.5 as number | null,
  silenceDurationMs: 800 as number | null,
  idleTimeoutMs: null as number | null,
  idleHangupCount: null as number | null,
  idleHangupText: '',
  status: false
})

function resetForm() {
  Object.assign(form, {
    name: '',
    provider: '',
    modelId: '',
    description: '',
    voice: undefined,
    greeting: '',
    instructions: '',
    turnDetectionThreshold: 0.5,
    silenceDurationMs: 800,
    idleTimeoutMs: null,
    idleHangupCount: null,
    idleHangupText: '',
    status: false
  })
  modelParamsText.value = ''
  voices.value = []
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  open.value = true
}

async function openEdit(record: AgentRow) {
  if (!record.id) return
  formLoading.value = true
  try {
    const res = await getAgent(record.id)
    const detail = res.data
    if (!detail) return
    editingId.value = detail.id
    Object.assign(form, {
      name: detail.name ?? '',
      provider: detail.provider ?? '',
      modelId: detail.modelId,
      description: detail.description ?? '',
      voice: detail.voice ?? undefined,
      greeting: detail.greeting ?? '',
      instructions: detail.instructions ?? '',
      turnDetectionThreshold: detail.turnDetectionThreshold ?? 0.5,
      silenceDurationMs: detail.silenceDurationMs ?? 800,
      idleTimeoutMs: detail.idleTimeoutMs ?? null,
      idleHangupCount: detail.idleHangupCount ?? null,
      idleHangupText: detail.idleHangupText ?? '',
      status: detail.status === true
    })
    modelParamsText.value =
      detail.modelParams && Object.keys(detail.modelParams).length
        ? JSON.stringify(detail.modelParams, null, 2)
        : ''
    await loadVoices(detail.modelId)
    resetFieldErrors()
    open.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function loadVoices(modelId?: string) {
  if (!modelId) {
    voices.value = []
    return
  }
  try {
    const res = await listAgentVoices(modelId)
    voices.value = res.data ?? []
  } catch (e) {
    voices.value = []
    message.error(getErrorMessage(e))
  }
}

async function handleModelChange(modelId: string) {
  const model = props.models.find((item) => item.id === modelId)
  form.provider = model?.provider ?? ''
  form.voice = undefined
  await loadVoices(modelId)
}

function buildPayload(): AgentPayload | null {
  if (!form.name.trim()) {
    failField('name', '智能体名称不能为空')
    return null
  }
  if (form.name.trim().length > 30) {
    failField('name', '智能体名称不能超过 30 个字符')
    return null
  }
  if (!form.modelId) {
    failField('modelId', '请选择智能体模型')
    return null
  }
  if (!form.provider) {
    failField('modelId', '所选模型没有厂商信息，请重新选择模型')
    return null
  }
  if (form.instructions.length > 20000) {
    failField('instructions', '系统提示词不能超过 20000 个字符')
    return null
  }
  if (form.idleHangupCount && form.idleTimeoutMs === null) {
    failField('idleTimeoutMs', '设置静默挂机次数前，请先设置静默引导超时')
    return null
  }

  let modelParams: Record<string, unknown> | null = null
  const text = modelParamsText.value.trim()
  if (text) {
    try {
      const parsed = JSON.parse(text) as unknown
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        failField('modelParamsText', '模型参数必须是 JSON 对象，例如 {"turnDetectionType":"server_vad"}')
        return null
      }
      modelParams = parsed as Record<string, unknown>
    } catch {
      failField('modelParamsText', '模型参数不是合法 JSON，请检查格式')
      return null
    }
  }

  return {
    id: editingId.value ?? undefined,
    name: form.name.trim(),
    provider: form.provider,
    modelId: form.modelId,
    description: form.description.trim() || undefined,
    voice: form.voice || undefined,
    greeting: form.greeting.trim() || undefined,
    instructions: form.instructions.trim() || undefined,
    turnDetectionThreshold: form.turnDetectionThreshold ?? 0.5,
    silenceDurationMs: form.silenceDurationMs ?? 800,
    idleTimeoutMs: form.idleTimeoutMs,
    idleHangupCount: form.idleHangupCount,
    idleHangupText: form.idleHangupText.trim() || undefined,
    modelParams,
    status: form.status
  }
}

async function submitForm() {
  const payload = buildPayload()
  if (!payload) return
  resetFieldErrors()
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateAgent(payload)
    } else {
      await createAgent(payload)
    }
    message.success(editingId.value ? '智能体已保存，下次呼叫生效' : '智能体已创建')
    open.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}
</script>

<template>
    <el-drawer
 v-model="open"
      :title="editingId ? '编辑智能体' : '新建智能体'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="智能体名称"
 required

              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" :maxlength="30" placeholder="如 售后回访助手" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用" >
              <el-switch v-model="form.status" />
            <div class="form-hint">停用后新呼叫不再装配该智能体</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="模型"
 required

              :error="fieldHelp('modelId')"
            >
              <el-select
 v-model="form.modelId"
placeholder="选择底座已配置的模型"

                @change="handleModelChange"
              >
<el-option v-for="(opt, optIdx) in models.map((item) => ({ label: `${item.name}（${item.model}）`, value: item.id }))" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="厂商">
              <el-input :value="form.provider" disabled placeholder="随模型自动带出" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="音色" >
              <el-select
 v-model="form.voice"
 clearable
placeholder="不选则使用模型默认音色"

              >
<el-option v-for="(opt, optIdx) in voiceOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">只列出该模型下已配置的音色</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="描述">
              <el-input v-model="form.description" :maxlength="999" placeholder="这个智能体负责什么" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="开场语" >
          <el-input type="textarea"
 v-model="form.greeting"
            :rows="2"
            :maxlength="1999"
 show-word-limit
placeholder="您好，这里是心飞客服，请问有什么可以帮您？"
          />
        <div class="form-hint">留空则由模型先开口；支持 ${变量ID.label} 占位符</div>
</el-form-item>

        <el-form-item
 label="系统提示词"


          :error="fieldHelp('instructions')"
        >
          <el-input type="textarea"
 v-model="form.instructions"
            :rows="9"
            :maxlength="20000"
 show-word-limit
placeholder="你是一名专业的客服坐席……"
          />
        <div class="form-hint">角色、语气、业务边界和禁止事项都在这里约束，最多 20000 字符</div>
</el-form-item>

        <el-divider content-position="left">语音与断句</el-divider>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="VAD 阈值" >
              <el-input-number class="xf-w-full"
 v-model="form.turnDetectionThreshold"
                :min="-1"
                :max="1"
                :step="0.05"

              />
            <div class="form-hint">[-1,1]，越低越灵敏</div>
</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="断句静音（毫秒）" >
              <el-input-number class="xf-w-full"
 v-model="form.silenceDurationMs"
                :min="200"
                :max="6000"
                :step="100"

              />
            <div class="form-hint">[200,6000]</div>
</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="静默引导（毫秒）"


              :error="fieldHelp('idleTimeoutMs')"
            >
              <el-input-number class="xf-w-full"
 v-model="form.idleTimeoutMs"
                :min="5000"
                :max="30000"
                :step="1000"

placeholder="不启用"
              />
            <div class="form-hint">留空则不提示，[5000,30000]</div>
</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="静默几次后挂机" >
              <el-input-number class="xf-w-full"
 v-model="form.idleHangupCount"
                :min="1"
                :max="10"

placeholder="不挂机"
              />
            <div class="form-hint">留空则不挂机，1-10 次</div>
</el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="静默挂机结束语" >
              <el-input v-model="form.idleHangupText" :maxlength="999" placeholder="感谢您的来电，再见。" />
            <div class="form-hint">留空由模型自动生成</div>
</el-form-item>
          </el-col>
        </el-row>

        <el-form-item
 label="模型特异参数"


          :error="fieldHelp('modelParamsText')"
        >
          <el-input type="textarea"
 v-model="modelParamsText"
            :rows="3"
placeholder='例如 {"turnDetectionType":"server_vad","maxCallSeconds":300,"maxDailySeconds":1800}'
          />
        <div class="form-hint">JSON 对象，留空使用模型默认；额度护栏可填 maxCallSeconds（单通上限秒）/ maxDailySeconds（单日上限秒）/ quotaHangupText（超限结束语），0 表示不限</div>
</el-form-item>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="open = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
        </div>
      </template>
    </el-drawer>
</template>
