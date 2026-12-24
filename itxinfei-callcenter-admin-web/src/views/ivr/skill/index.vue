<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { Plus, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
import {
  ACTION_TYPE_OPTIONS,
  ACTION_TYPE_LABELS,
  HOOK_ALLOWED_ACTIONS,
  HOOK_POINT_LABELS,
  HOOK_POINT_OPTIONS,
  RULE_TYPE_LABELS,
  SKILL_TYPE_LABELS,
  SKILL_TYPE_OPTIONS,
  changeAgentSkillEnabled,
  createAgentSkill,
  getAgentSkill,
  pageAgentSkills,
  removeAgentSkill,
  simulateAgentSkill,
  updateAgentSkill,
  type ActionConfig,
  type RuleConfig,
  type SkillActionType,
  type SkillDetail,
  type SkillHookPoint,
  type SkillPayload,
  type SkillRow,
  type SkillSimulateResult,
  type SkillType
} from '@/apis/agentSkill'
import { pageAgents, type AgentRow } from '@/apis/agent'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import SkillActionEditor from '@/components/SkillActionEditor.vue'
import SkillRuleEditor from '@/components/SkillRuleEditor.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { xfTagType } from '@/consts/status'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「编码/动作/顺序/创建时间」 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出技能列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有技能" */
const loadError = ref(false)
const list = ref<SkillRow[]>([])
const total = ref(0)
const agents = ref<AgentRow[]>([])
const query = reactive({
  agentId: undefined as Id | undefined,
  skillName: '',
  skillType: undefined as SkillType | undefined,
  hookPoint: undefined as SkillHookPoint | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const agentOptions = computed(() => agents.value.map((item) => ({ label: item.name, value: item.id })))

function agentName(agentId?: Id) {
  if (agentId === undefined || agentId === null) return '—'
  const hit = agents.value.find((item) => String(item.id) === String(agentId))
  return hit?.name ?? String(agentId)
}


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

function hookLabel(value?: string) {
  if (!value) return '—'
  return HOOK_POINT_LABELS[value] ?? value
}

function actionLabel(value?: string) {
  if (!value) return '—'
  return ACTION_TYPE_LABELS[value] ?? value
}

function ruleSummary(config?: RuleConfig | null) {
  if (!config || !config.rules?.length) return '无条件触发'
  return config.rules.map((rule) => RULE_TYPE_LABELS[rule.type] ?? rule.type).join(config.logic === 'OR' ? ' / ' : ' + ')
}

async function loadAgents() {
  try {
    const res = await pageAgents({ pageNum: 1, pageSize: 100 })
    agents.value = res.data?.list ?? []
  } catch (e) {
    agents.value = []
  }
}

const hasFilter = computed(
  () =>
    Boolean(query.skillName.trim()) ||
    query.agentId !== undefined ||
    query.skillType !== undefined ||
    query.hookPoint !== undefined ||
    query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '技能列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有技能，换个条件再试'
      : '还没有智能体技能，先从一条关键词话术或工具调用开始'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageAgentSkills({ ...query, skillName: query.skillName.trim() || undefined })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.agentId = undefined
  query.skillName = ''
  query.skillType = undefined
  query.hookPoint = undefined
  query.enabled = undefined
  query.pageNum = 1
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

/** ---------------- 技能试跑 ---------------- */
const simVisible = ref(false)
const simLoading = ref(false)
const simTarget = ref<SkillRow | null>(null)
const simResult = ref<SkillSimulateResult | null>(null)
const simForm = reactive({
  userText: '',
  botText: '',
  turnSeq: 1,
  durationMinutes: 0,
  varsText: ''
})

function openSimulate(record: SkillRow) {
  simTarget.value = record
  simResult.value = null
  simForm.userText = ''
  simForm.botText = ''
  simForm.turnSeq = 1
  simForm.durationMinutes = 0
  simForm.varsText = ''
  simVisible.value = true
}

async function submitSimulate() {
  if (!simTarget.value) return
  let variables: Record<string, unknown> | undefined
  if (simForm.varsText.trim()) {
    try {
      const parsed = JSON.parse(simForm.varsText)
      if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) {
        message.warning('会话变量需是 JSON 对象，例如 {"level": 1}')
        return
      }
      variables = parsed as Record<string, unknown>
    } catch {
      message.warning('会话变量不是合法 JSON，请检查格式')
      return
    }
  }
  simLoading.value = true
  try {
    const res = await simulateAgentSkill(simTarget.value.id, {
      userText: simForm.userText.trim() || undefined,
      botText: simForm.botText.trim() || undefined,
      turnSeq: simForm.turnSeq,
      durationMinutes: simForm.durationMinutes,
      variables
    })
    simResult.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    simLoading.value = false
  }
}

const formVisible = ref(false)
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
const VAR_SAMPLE = '{"level": 1, "member": true}'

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

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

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

async function openEdit(record: SkillRow) {
  editingId.value = record.id
  resetFieldErrors()
  resetForm()
  formVisible.value = true
  try {
    const res = await getAgentSkill(record.id)
    if (res.data) applyDetail(res.data)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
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
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function toggleEnabled(record: SkillRow, checked: boolean) {
  try {
    await changeAgentSkillEnabled(record.id, checked)
    record.enabled = checked
    message.success(checked ? '已启用，新会话装配该技能' : '已停用，新会话不再装配')
  } catch (e) {
    message.error(getErrorMessage(e))
    fetchList()
  }
}

function confirmRemove(record: SkillRow) {
  confirmAction({
    title: '删除技能',
    content: `确认删除技能「${record.skillName}」？删除后该智能体的实时会话不再执行这条技能。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeAgentSkill(record.id)
        message.success('技能已删除')
        if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  loadAgents()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <el-tooltip content="链路型技能挂在固定钩子上，条件命中即执行，不消耗模型调用；工具型技能交给模型自行判断何时调用，描述就是模型唯一的判断依据。挂载点决定能做什么动作：电话接通时不能播话术，电话结束时不能挂机。">
            <el-button type="text" circle aria-label="技能说明"><QuestionFilled /></el-button>
          </el-tooltip>
        </span>
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">所属智能体</span>
            <el-select class="xf-w-110"
 v-model="query.agentId"
 clearable
 filterable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in agentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">技能</span>
            <el-input class="xf-w-110" v-model="query.skillName" clearable placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">类型</span>
            <el-select class="xf-w-100"
 v-model="query.skillType"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in SKILL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">挂载点</span>
            <el-select class="xf-w-100"
 v-model="query.hookPoint"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in HOOK_POINT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-90"
 v-model="query.enabled"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: '已启用', value: true },
                { label: '已停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">
          <Search />
          查询
        </el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建技能' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="skillName" label="技能名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="所属智能体" show-overflow-tooltip>
        <template #default="{ row }">
        {{ agentName(row.agentId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="类型" width="76">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.skillType === 'FUNCTION' ? 'purple' : 'cyan')">
        {{ SKILL_TYPE_LABELS[row.skillType] ?? row.skillType }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="挂载点" width="100">
        <template #default="{ row }">
        {{ hookLabel(row.hookPoint) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="66">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="simulate" @click="openSimulate(row)">试跑</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="skillName" label="技能名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="所属智能体" show-overflow-tooltip>
        <template #default="{ row }">
        {{ agentName(row.agentId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="skillCode" label="编码" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.skillCode || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="类型" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.skillType === 'FUNCTION' ? 'purple' : 'cyan')">
        {{ SKILL_TYPE_LABELS[row.skillType] ?? row.skillType }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="挂载点" width="110">
        <template #default="{ row }">
        {{ hookLabel(row.hookPoint) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="动作" width="96">
        <template #default="{ row }">
        {{ actionLabel(row.actionType) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="orderNo" label="顺序" width="60">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用" width="70">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="createTime" label="创建时间" width="150">
        <template #default="{ row }">
        {{ formatListTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="simulate" @click="openSimulate(row)">试跑</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建技能</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <el-pagination
        :current-page="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
        @change="onTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.skillName }}</div>
              <div class="xf-mcard__sub">{{ agentName(item.agentId) }} · {{ item.skillCode || '无编码' }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>类型 / 挂载点</span>
                <b>{{ SKILL_TYPE_LABELS[item.skillType] }} · {{ hookLabel(item.hookPoint) }}</b>
              </div>
              <div class="xf-mcard__row"><span>动作</span><b>{{ actionLabel(item.actionType) }}</b></div>
              <div class="xf-mcard__row">
                <span>启用</span>
                <el-switch :model-value="item.enabled" size="small" @change="(checked: boolean) => toggleEnabled(item, checked)" />
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="simulate" @click="openSimulate(item)">试跑</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="handleMobilePage"
        />
      </template>
    </div>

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

    <el-dialog
 v-model="simVisible"
      :title="`技能试跑 · ${simTarget?.skillName ?? ''}`"
      
      :width="isMobile ? '100%' : 640"
      
      
      
    >
      <div class="section-tip">
        用样例会话数据评估触发条件，不执行动作、不发起呼叫。含「模型理解」规则的技能按未命中处理，最终以真实通话为准。
      </div>
      <el-form label-position="top">
        <el-form-item label="模拟用户说的话">
          <el-input type="textarea" v-model="simForm.userText" :rows="3" placeholder="如 我要退订这个套餐" />
        </el-form-item>
        <el-form-item label="模拟 AI 上一轮回复（关键词识别 AI 时用）">
          <el-input type="textarea" v-model="simForm.botText" :rows="2" placeholder="留空表示当前轮没有 AI 文本" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="当前轮次">
              <el-input-number class="xf-w-full" v-model="simForm.turnSeq" :min="1" :max="999" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="已通话分钟数">
              <el-input-number class="xf-w-full" v-model="simForm.durationMinutes" :min="0" :max="1440" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="会话变量（JSON 对象，可选）">
          <el-input type="textarea" v-model="simForm.varsText" :rows="3" :placeholder="VAR_SAMPLE" />
        </el-form-item>
      </el-form>

      <el-alert
 v-if="simResult"
        :type="simResult.matched ? 'success' : 'warning'"
 show-icon
 :title="simResult.matched ? '条件命中：真实通话到这一步会执行该技能动作' : '条件未命中：真实通话到这一步不会触发'"
      >
        <template>
          <div class="sim-desc">
            <div v-if="simResult.ruleSummary.length">
              <b>规则：</b>
              <div v-for="(line, index) in simResult.ruleSummary" :key="index">· {{ line }}</div>
            </div>
            <div v-else>该技能没有配置触发条件。</div>
            <div v-if="simResult.note" class="sim-note">{{ simResult.note }}</div>
          </div>
        </template>
      </el-alert>
    <template #footer>
          <el-button @click="simVisible = false">关闭</el-button>
          <el-button type="primary" :loading="simLoading" @click="submitSimulate">开始试跑</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.section-title {
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
  margin: var(--xf-gap-xs) 0 var(--xf-gap);
}

.sim-desc {
  font-size: var(--xf-font-xs);
  line-height: 20px;
}

.sim-note {
  margin-top: var(--xf-gap-xs);
  color: var(--xf-warn);
}

.section-body {
  padding: var(--xf-gap) var(--xf-gap-md);
  margin-bottom: var(--xf-gap);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
}

.section-tip {
  margin: 0 0 var(--xf-gap-md);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

@media (max-width: 900px) {
  .section-body {
    padding: var(--xf-gap);
  }
}
</style>
