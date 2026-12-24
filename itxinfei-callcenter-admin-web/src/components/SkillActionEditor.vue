<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { Delete, Plus } from '@element-plus/icons-vue'
import {
  ACTION_TYPE_LABELS,
  ACTION_TYPE_OPTIONS,
  BODY_TYPE_OPTIONS,
  type ActionConfig,
  type SkillActionType
} from '@/apis/agentSkill'

const props = withDefaults(
  defineProps<{
    model?: ActionConfig | null
    allowed?: SkillActionType[]
  }>(),
  { model: null, allowed: () => ACTION_TYPE_OPTIONS.map((item) => item.value as SkillActionType) }
)

const typeOptions = computed(() =>
  ACTION_TYPE_OPTIONS.filter((item) => props.allowed.includes(item.value as SkillActionType))
)

/** 动作类型与父级 model.type 双向同步：挂载点变更时父级才能拿到当前真实动作做合法性判定 */
const type = computed<SkillActionType>({
  get: () => {
    const current = props.model?.type as SkillActionType | undefined
    if (current && props.allowed.includes(current)) return current
    return (typeOptions.value[0]?.value ?? 'SAY') as SkillActionType
  },
  set: (value: SkillActionType) => {
    if (props.model) props.model.type = value
  }
})

// 挂载点收窄可选动作后，把已经不合法的动作落到第一个合法动作上，避免提交时被后端打回
watch(
  () => props.allowed,
  () => {
    const current = props.model?.type as SkillActionType | undefined
    const first = typeOptions.value[0]?.value as SkillActionType | undefined
    if (props.model && (!current || !props.allowed.includes(current)) && first) {
      props.model.type = first
    }
  },
  { deep: true }
)
const contentType = ref('')
const instructionContent = ref('')
const hangupMessage = ref('')
const seatName = ref('')
const ringTime = ref(10)
const smsCode = ref('')
const smsPhone = ref('${phone}')
const smsParamsText = ref('')
const variableRows = ref<Array<{ name: string; value: string }>>([{ name: '', value: '' }])
const url = ref('')
const method = ref<'GET' | 'POST'>('GET')
const bodyType = ref<'FORM' | 'JSON' | 'RAW'>('FORM')
const timeoutMs = ref(5000)
const replaceAi = ref(false)
const httpContent = ref('')
const headersText = ref('')
const contextParamsText = ref('')
const httpVariablesText = ref('')
const parametersText = ref('')

function reset() {
  const action = props.model
  const nextType = action?.type && props.allowed.includes(action.type) ? action.type : typeOptions.value[0]?.value
  type.value = (nextType ?? 'SAY') as SkillActionType
  contentType.value = action?.say?.content ?? ''
  instructionContent.value = action?.instruction?.content ?? ''
  hangupMessage.value = action?.hangup?.message ?? ''
  seatName.value = action?.transfer?.seatName ?? ''
  ringTime.value = action?.transfer?.ringTime ?? 10
  smsCode.value = action?.sms?.smsCode ?? ''
  smsPhone.value = action?.sms?.phone ?? '${phone}'
  smsParamsText.value = action?.sms?.templateParams ? JSON.stringify(action.sms.templateParams, null, 2) : ''
  variableRows.value = action?.variable?.variables?.length
    ? action.variable.variables.map((item) => ({ name: item.name ?? '', value: item.value ?? '' }))
    : [{ name: '', value: '' }]
  url.value = action?.http?.url ?? ''
  method.value = (action?.http?.method as 'GET' | 'POST') ?? 'GET'
  bodyType.value = (action?.http?.bodyType as 'FORM' | 'JSON' | 'RAW') ?? 'FORM'
  timeoutMs.value = action?.http?.timeoutMs ?? 5000
  replaceAi.value = action?.http?.replaceAi ?? false
  httpContent.value = action?.http?.content ?? ''
  headersText.value = action?.http?.headers && Object.keys(action.http.headers).length
    ? JSON.stringify(action.http.headers, null, 2)
    : ''
  contextParamsText.value = action?.http?.contextParams && Object.keys(action.http.contextParams).length
    ? JSON.stringify(action.http.contextParams, null, 2)
    : ''
  httpVariablesText.value = action?.http?.variables && Object.keys(action.http.variables).length
    ? JSON.stringify(action.http.variables, null, 2)
    : ''
  parametersText.value = action?.parameters ? JSON.stringify(action.parameters, null, 2) : '{"type":"object","properties":{},"required":[]}'
}

watch(() => props.model, reset, { immediate: true, deep: true })

function parseJson(text: string, label: string): unknown {
  if (!text.trim()) return undefined
  try {
    return JSON.parse(text)
  } catch (e) {
    throw new Error(`${label} 不是合法 JSON`)
  }
}

/** 页面提交时调用：把表单拼回后端 ActionDTO 结构，JSON 不合法时抛错 */
function collect(): ActionConfig {
  const parameters = (parseJson(parametersText.value, '模型入参') ?? { type: 'object', properties: {}, required: [] }) as Record<string, unknown>
  const action: ActionConfig = { type: type.value, parameters: parameters as ActionConfig['parameters'] }

  if (type.value === 'SAY') {
    action.say = { content: contentType.value.trim() }
  } else if (type.value === 'INSTRUCTION_SAY') {
    action.instruction = { content: instructionContent.value.trim() }
  } else if (type.value === 'HANGUP') {
    action.hangup = { message: hangupMessage.value.trim() || undefined }
  } else if (type.value === 'TRANSFER') {
    action.transfer = { seatName: seatName.value.trim(), ringTime: Number(ringTime.value) }
  } else if (type.value === 'SMS') {
    action.sms = {
      smsCode: smsCode.value.trim(),
      phone: smsPhone.value.trim(),
      templateParams: (parseJson(smsParamsText.value, '短信模板参数') ?? {}) as Record<string, string>
    }
  } else if (type.value === 'VARIABLE') {
    action.variable = {
      variables: variableRows.value
        .map((item) => ({ name: item.name.trim(), value: item.value.trim() }))
        .filter((item) => item.name || item.value)
    }
  } else if (type.value === 'HTTP') {
    action.http = {
      url: url.value.trim(),
      method: method.value,
      bodyType: bodyType.value,
      timeoutMs: Number(timeoutMs.value),
      replaceAi: replaceAi.value,
      content: httpContent.value.trim(),
      headers: (parseJson(headersText.value, '请求头') ?? {}) as Record<string, string>,
      contextParams: (parseJson(contextParamsText.value, '上下文参数') ?? {}) as Record<string, string>,
      variables: (parseJson(httpVariablesText.value, '返回变量映射') ?? {}) as Record<string, unknown>
    }
  }
  return action
}

defineExpose({ collect })

function addVariable() {
  variableRows.value.push({ name: '', value: '' })
}

function removeVariable(index: number) {
  variableRows.value.splice(index, 1)
}
</script>

<template>
  <div class="action-editor">
    <el-form-item label="执行动作类型" required>
      <el-select class="xf-w-220" v-model="type"  >
<el-option v-for="(opt, optIdx) in typeOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
      <span class="action-editor__hint">可选项按挂载点过滤，运行期不允许的动作这里直接不出现</span>
    </el-form-item>

    <div v-if="type === 'SAY'" class="action-box">
      <el-form-item label="播放内容" required>
        <el-input type="textarea" v-model="contentType" :rows="2" :maxlength="999" placeholder="直接朗读给用户，支持 \${变量} 占位符" />
      </el-form-item>
    </div>

    <div v-else-if="type === 'INSTRUCTION_SAY'" class="action-box">
      <el-form-item label="播读指令" required>
        <el-input type="textarea"
 v-model="instructionContent"
          :rows="2"
          :maxlength="999"
 placeholder="作为系统指令交给模型，由模型结合上下文自然表达"
        />
      </el-form-item>
    </div>

    <div v-else-if="type === 'HANGUP'" class="action-box">
      <el-form-item label="结束语（可选）">
        <el-input v-model="hangupMessage" :maxlength="200" placeholder="挂机前最后一句，可留空" />
      </el-form-item>
    </div>

    <div v-else-if="type === 'TRANSFER'" class="action-box">
      <el-row :gutter="16">
        <el-col :span="14">
          <el-form-item label="转接坐席组" required>
            <el-input v-model="seatName" :maxlength="100" placeholder="技能组名称或队列名，支持 \${变量}" />
          </el-form-item>
        </el-col>
        <el-col :span="10">
          <el-form-item label="振铃时长（秒）">
            <el-input-number class="xf-w-full" v-model="ringTime" :min="1" :max="60" />
          </el-form-item>
        </el-col>
      </el-row>
    </div>

    <div v-else-if="type === 'SMS'" class="action-box">
      <el-row :gutter="16">
        <el-col :span="10">
          <el-form-item label="短信编码" required>
            <el-input v-model="smsCode" placeholder="短信模板编码" />
          </el-form-item>
        </el-col>
        <el-col :span="14">
          <el-form-item label="手机号码" required>
            <el-input v-model="smsPhone" placeholder="固定号码或 \${phone} 占位符" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item label="模板参数 JSON">
        <el-input type="textarea" v-model="smsParamsText" :rows="2" placeholder="可选，如 姓名 与占位符映射" />
      </el-form-item>
    </div>

    <div v-else-if="type === 'VARIABLE'" class="action-box">
      <div class="action-editor__label">写入变量（至少一条）</div>
      <div v-for="(row, index) in variableRows" :key="index" class="var-row">
        <el-input class="xf-w-180" v-model="row.name" placeholder="变量名" />
        <el-input class="xf-w-240" v-model="row.value" placeholder="变量值，支持 \${变量}" />
        <a class="var-row__remove" @click="removeVariable(index)">
          <Delete />
        </a>
      </div>
      <el-button size="small" @click="addVariable" class="xf-btn-dashed" >
        <Plus />
        添加变量
      </el-button>
    </div>

    <div v-else-if="type === 'HTTP'" class="action-box">
      <el-form-item label="接口地址" required>
        <el-input v-model="url" placeholder="http 或 https 开头" />
      </el-form-item>
      <el-row :gutter="16">
        <el-col :span="6">
          <el-form-item label="请求方式">
            <el-select v-model="method"  >
<el-option v-for="(opt, optIdx) in [{ label: 'GET', value: 'GET' }, { label: 'POST', value: 'POST' }]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="请求体形态">
            <el-select v-model="bodyType"  >
<el-option v-for="(opt, optIdx) in BODY_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="超时（毫秒）">
            <el-input-number class="xf-w-full" v-model="timeoutMs" :min="500" :max="30000" :step="500" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="代替 AI 回复">
            <el-switch v-model="replaceAi" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item v-if="replaceAi" label="代播内容" required>
        <el-input type="textarea" v-model="httpContent" :rows="2" placeholder="接口返回后直接播报的内容，支持 \${变量}" />
      </el-form-item>
      <el-row :gutter="12">
        <el-col :span="8">
          <el-form-item label="请求头 JSON">
            <el-input type="textarea" v-model="headersText" :rows="3" placeholder="可选，如鉴权头" />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="上下文参数 JSON">
            <el-input type="textarea" v-model="contextParamsText" :rows="3" placeholder="参数名与 \${变量} 映射" />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="返回变量映射 JSON">
            <el-input type="textarea" v-model="httpVariablesText" :rows="3" placeholder="变量名与返回路径映射" />
          </el-form-item>
        </el-col>
      </el-row>
    </div>

    <el-form-item label="模型入参结构（JSON Schema）">
      <el-input type="textarea"
 v-model="parametersText"
        :rows="4"
 placeholder="工具型技能才需要；链路型留默认空结构即可"
      />
      <span class="action-editor__hint">required 里的参数必须在 properties 中定义，保存时后端会校验</span>
    </el-form-item>
  </div>
</template>

<style scoped lang="less">
.action-editor__hint {
  margin-left: var(--xf-gap);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.action-editor__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
  margin-bottom: var(--xf-gap-xs);
}

.action-box {
  padding: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
}

.var-row {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-xs);
}

.var-row__remove {
  color: var(--xf-danger);
}
</style>
