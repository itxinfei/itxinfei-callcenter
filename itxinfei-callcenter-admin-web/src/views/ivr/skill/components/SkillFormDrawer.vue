<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  ACTION_TYPE_LABELS,
  ACTION_TYPE_OPTIONS,
  HOOK_ALLOWED_ACTIONS,
  HOOK_POINT_OPTIONS,
  RULE_TYPE_LABELS,
  SKILL_TYPE_OPTIONS,
  createAgentSkill,
  getAgentSkill,
  updateAgentSkill,
  type ActionConfig,
  type RuleConfig,
  type SkillActionType,
  type SkillDetail,
  type SkillHookPoint,
  type SkillPayload,
  type SkillRow,
  type SkillType
} from '@/apis/agentSkill'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import SkillActionEditor from '@/components/SkillActionEditor.vue'
import SkillRuleEditor from '@/components/SkillRuleEditor.vue'

const props = defineProps<{
  open: boolean
  record: SkillRow | null
  isMobile: boolean
  agentOptions: { label: string; value: Id }[]
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const actionRef = ref<InstanceType<typeof SkillActionEditor> | null>(null)
const form = reactive({
  agentId: undefined as Id | undefined,
  skillName: '',
  skillCode: '',
  description: '',
  skillType: 'FUNCTION' as SkillType,
  hookPoint: 'interceptUserText' as SkillHookPoint,
  orderNo: 0,
  enabled: true,
  condition: { logic: 'AND', rules: [] } as RuleConfig,
  action: null as ActionConfig | null
})

const isFunction = computed(() => form.skillType === 'FUNCTION')

function defaultAction(type: SkillActionType): ActionConfig {
  const base: ActionConfig = { type, parameters: { type: 'object', properties: {}, required: [] } }
  if (type === 'SAY') base.say = { content: '' }
  else if (type === 'INSTRUCTION_SAY') base.instruction = { content: '' }
  else if (type === 'HANGUP') base.hangup = { message: '' }
  else if (type === 'TRANSFER') base.transfer = { seatName: '', ringTime: 10 }
  else if (type === 'SMS') base.sms = { smsCode: '', phone: '${phone}', templateParams: {} }
  else if (type === 'VARIABLE') base.variable = { variables: [{ name: '', value: '' }] }
  else if (type === 'HTTP') {
    base.http = {
      url: '',
      method: 'GET',
      bodyType: 'FORM',
      timeoutMs: 5000,
      replaceAi: false,
      content: '',
      headers: {},
      contextParams: {},
      variables: {}
    }
  }
  return base
}

const allowedActions = computed<SkillActionType[]>(() => {
  if (isFunction.value) return ACTION_TYPE_OPTIONS.map((item) => item.value as SkillActionType)
  return HOOK_ALLOWED_ACTIONS[form.hookPoint] ?? ['HTTP']
})

function resetForm() {
  form.agentId = undefined
  form.skillName = ''
  form.skillCode = ''
  form.description = ''
  form.skillType = 'FUNCTION'
  form.hookPoint = 'interceptUserText'
  form.orderNo = 0
  form.enabled = true
  form.condition = { logic: 'AND', rules: [] }
  form.action = defaultAction('SAY')
}

function onSkillTypeChange(value: SkillType) {
  if (value === 'FUNCTION') {
    form.skillCode = ''
    form.orderNo = 0
  } else if (!form.condition) {
    form.condition = { logic: 'AND', rules: [] }
  }
  ensureActionAllowed()
}

/** 挂载点换了以后，原先选的动作可能不被允许，自动切成第一个合法动作并提示 */
function ensureActionAllowed() {
  const allowed = allowedActions.value
  const current = form.action?.type
  if (current && allowed.includes(current)) return
  const next = allowed[0]
  if (!next) return
  form.action = defaultAction(next)
  message.info(`当前挂载点不支持原动作，已切换为「${ACTION_TYPE_LABELS[next]}」`)
}

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    resetForm()
    editingId.value = props.record?.id ?? null
    if (!props.record) return
    getAgentSkill(props.record.id)
      .then((res) => {
        if (res.data) applyDetail(res.data)
      })
      .catch((e) => {
        message.error(getErrorMessage(e))
      })
  }
)

function applyDetail(detail: SkillDetail) {
  form.agentId = detail.agentId
  form.skillName = detail.skillName ?? ''
  form.skillCode = detail.skillCode ?? ''
  form.description = detail.description ?? ''
  form.skillType = detail.skillType ?? 'FUNCTION'
  form.hookPoint = (detail.hookPoint ?? 'interceptUserText') as SkillHookPoint
  form.orderNo = Number(detail.orderNo ?? 0)
  form.enabled = detail.enabled ?? true
  form.condition = detail.conditionJson ?? { logic: 'AND', rules: [] }
  form.action = detail.actionJson ?? defaultAction(isFunction.value ? 'SAY' : 'HTTP')
}

function ruleSummary(config?: RuleConfig | null) {
  if (!config || !config.rules?.length) return '无条件触发'
  return config.rules.map((rule) => RULE_TYPE_LABELS[rule.type] ?? rule.type).join(config.logic === 'OR' ? ' / ' : ' + ')
}

function validateForm() {
  if (!form.agentId) return failField('agentId', '请选择所属智能体')
  if (!form.skillName.trim()) return failField('skillName', '请填写技能名称')
  if (!form.description.trim()) return failField('description', '请填写技能描述')
  if (isFunction.value) {
    if (!form.skillCode.trim()) return failField('skillCode', '工具型技能必须填写技能编码')
    if (!/^[a-z][a-z0-9_]{0,63}$/.test(form.skillCode.trim()))
      return failField('skillCode', '技能编码只能用蛇形命名，如 query_order')
  } else {
    if (!form.hookPoint) return failField('hookPoint', '链路型技能必须选择挂载点')
    if (form.skillCode.trim() && !/^[a-z][a-z0-9_]{0,63}$/.test(form.skillCode.trim())) {
      return failField('skillCode', '技能编码只能用蛇形命名，如 query_order')
    }
    for (const rule of form.condition.rules) {
      if (rule.type === 'KEYWORD') {
        if (!rule.role?.length) return failField('condition', '关键词规则需要选择识别角色')
        if (rule.matchType === 0 && !rule.regex?.trim())
          return failField('condition', '正则匹配方式必须填写正则表达式')
        if (rule.matchType !== 0 && !rule.keyword?.length)
          return failField('condition', '关键词匹配方式至少填一个关键词')
      }
      if (rule.type === 'MODEL' && !rule.prompt?.trim())
        return failField('condition', '模型理解规则需要填写提示词')
      if (rule.type === 'ROUND' && !rule.turns?.length)
        return failField('condition', '交互轮次规则至少需要一个区间')
      if (rule.type === 'TIME' && !rule.timeSlots?.length)
        return failField('condition', '当前时间规则至少需要一个时间区间')
      if (rule.type === 'VARIABLE' && !rule.conditions?.length)
        return failField('condition', '变量规则至少需要一个条件')
    }
  }
  return true
}

async function submit() {
  if (!validateForm()) return
  resetFieldErrors()
  let action: ActionConfig
  try {
    action = actionRef.value?.collect() as ActionConfig
  } catch (e) {
    message.warning(getErrorMessage(e))
    return
  }
  if (!action) {
    message.warning('动作配置还没准备好，请重新打开弹窗')
    return
  }
  formLoading.value = true
  try {
    const payload: SkillPayload = {
      agentId: form.agentId,
      skillName: form.skillName.trim(),
      skillCode: form.skillCode.trim() || undefined,
      description: form.description.trim(),
      skillType: form.skillType,
      hookPoint: isFunction.value ? null : form.hookPoint,
      conditionJson: isFunction.value ? null : form.condition,
      actionJson: action,
      orderNo: isFunction.value ? 0 : Number(form.orderNo || 0),
      enabled: form.enabled
    }
    if (editingId.value !== null) {
      payload.id = editingId.value
      await updateAgentSkill(payload)
      message.success('技能已更新，新会话生效')
    } else {
      await createAgentSkill(payload)
      message.success('技能已创建')
    }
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
      :title="editingId !== null ? '编辑技能' : '新建技能'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <div class="section-title">基本信息</div>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="所属智能体"
 required
              
              :error="fieldHelp('agentId')"
            >
              <el-select
 v-model="form.agentId"
 filterable
 placeholder="选择后保存即挂到该智能体"
                
              >
<el-option v-for="(opt, optIdx) in agentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="技能名称"
 required
              
              :error="fieldHelp('skillName')"
            >
              <el-input v-model="form.skillName" :maxlength="50" placeholder="如 退订处理" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="技能类型" required>
              <el-select v-model="form.skillType"  @change="onSkillTypeChange" >
<el-option v-for="(opt, optIdx) in SKILL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="技能编码"
              :required="isFunction"
              
              :error="fieldHelp('skillCode')"
            >
              <el-input
 v-model="form.skillCode"
                :maxlength="50"
 placeholder="蛇形命名，如 query_order；工具型必填"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" inline-prompt />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item
 label="技能描述"
 required
          
          :error="fieldHelp('description')"
        >
          <el-input type="textarea"
 v-model="form.description"
            :rows="2"
            :maxlength="999"
 placeholder="工具型技能这是模型识别何时调用的关键依据，写清触发场景和能办成什么"
          />
        </el-form-item>

        <div class="section-title">触发条件</div>
        <div v-if="isFunction" class="section-tip">
          工具型技能由模型自主决定何时调用，不需要挂载点与条件。
        </div>
        <div v-else class="section-body">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="挂载点" required  :error="fieldHelp('hookPoint')">
                <el-select v-model="form.hookPoint"  @change="ensureActionAllowed" >
<el-option v-for="(opt, optIdx) in HOOK_POINT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="链内顺序（越小越先执行）">
                <el-input-number class="xf-w-full" v-model="form.orderNo" :min="0" :max="99" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="规则组合"  :error="fieldHelp('condition')">
            <SkillRuleEditor :model="form.condition" />
          </el-form-item>
          <div class="section-tip">
            当前规则：{{ ruleSummary(form.condition) }}；同挂载点多条技能按链内顺序串行执行
          </div>
        </div>

        <div class="section-title">执行动作</div>
        <SkillActionEditor ref="actionRef" :model="form.action" :allowed="allowedActions" />
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </div>
      </template>
    </el-drawer>
</template>

<style scoped lang="less">
@import './skill-shared.less';
</style>
