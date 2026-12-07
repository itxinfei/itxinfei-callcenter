<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { PlusOutlined, QuestionCircleOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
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

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '技能名称', dataIndex: 'skillName', width: 130, ellipsis: true },
        { title: '所属智能体', key: 'agent', ellipsis: true },
        { title: '类型', key: 'skillType', width: 76 },
        { title: '挂载点', key: 'hookPoint', width: 100 },
        { title: '启用', key: 'enabled', width: 66 },
        { title: '操作', key: 'action', width: 160 }
      ]
    : [
        { title: '技能名称', dataIndex: 'skillName', width: 130, ellipsis: true },
        { title: '所属智能体', key: 'agent', ellipsis: true },
        { title: '编码', dataIndex: 'skillCode', ellipsis: true },
        { title: '类型', key: 'skillType', width: 80 },
        { title: '挂载点', key: 'hookPoint', width: 110 },
        { title: '动作', key: 'actionType', width: 96 },
        { title: '顺序', dataIndex: 'orderNo', width: 60 },
        { title: '启用', key: 'enabled', width: 70 },
        { title: '创建时间', dataIndex: 'createTime', width: 150 },
        { title: '操作', key: 'action', width: 170 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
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

function onTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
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
          <a-tooltip title="链路型技能挂在固定钩子上，条件命中即执行，不消耗模型调用；工具型技能交给模型自行判断何时调用，描述就是模型唯一的判断依据。挂载点决定能做什么动作：电话接通时不能播话术，电话结束时不能挂机。">
            <a-button type="text" shape="circle" aria-label="技能说明"><QuestionCircleOutlined /></a-button>
          </a-tooltip>
        </span>
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">所属智能体</span>
            <a-select class="xf-w-110"
              v-model:value="query.agentId"
              allow-clear
              show-search
              option-filter-prop="label"
              placeholder="全部"
              :options="agentOptions"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">技能</span>
            <a-input class="xf-w-110" v-model:value="query.skillName" allow-clear placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">类型</span>
            <a-select class="xf-w-100"
              v-model:value="query.skillType"
              allow-clear
              placeholder="全部"
              :options="SKILL_TYPE_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">挂载点</span>
            <a-select class="xf-w-100"
              v-model:value="query.hookPoint"
              allow-clear
              placeholder="全部"
              :options="HOOK_POINT_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-90"
              v-model:value="query.enabled"
              allow-clear
              placeholder="全部"
              :options="[
                { label: '已启用', value: true },
                { label: '已停用', value: false }
              ]"
            />
          </div>
        </template>
        <a-button type="primary" @click="search">
          <SearchOutlined />
          查询
        </a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建技能' }}
          </a-button>
        </div>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'agent'">{{ agentName(record.agentId) }}</template>
          <template v-else-if="column.key === 'skillType'">
            <a-tag :color="record.skillType === 'FUNCTION' ? 'purple' : 'cyan'">
              {{ SKILL_TYPE_LABELS[record.skillType] ?? record.skillType }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'hookPoint'">{{ hookLabel(record.hookPoint) }}</template>
          <template v-else-if="column.key === 'actionType'">{{ actionLabel(record.actionType) }}</template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch :checked="record.enabled" size="small" @change="(checked: boolean) => toggleEnabled(record, checked)" />
          </template>
          <template v-else-if="column.dataIndex === 'skillCode'">{{ record.skillCode || '—' }}</template>
          <template v-else-if="column.dataIndex === 'createTime'">{{ formatListTime(record.createTime) }}</template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="simulate" @click="openSimulate(record)">试跑</a-menu-item>
                    <a-menu-item key="remove" @click="confirmRemove(record)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建技能</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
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
                <a-switch :checked="item.enabled" size="small" @change="(checked: boolean) => toggleEnabled(item, checked)" />
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="simulate" @click="openSimulate(item)">试跑</a-menu-item>
                    <a-menu-item key="remove" @click="confirmRemove(item)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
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

    <a-drawer
      v-model:open="formVisible"
      :title="editingId !== null ? '编辑技能' : '新建技能'"
      :width="isMobile ? '100%' : 720"
      destroy-on-close
    >
      <a-form layout="vertical">
        <div class="section-title">基本信息</div>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="所属智能体"
              required
              :validate-status="fieldStatus('agentId')"
              :help="fieldHelp('agentId')"
            >
              <a-select
                v-model:value="form.agentId"
                show-search
                option-filter-prop="label"
                placeholder="选择后保存即挂到该智能体"
                :options="agentOptions"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="技能名称"
              required
              :validate-status="fieldStatus('skillName')"
              :help="fieldHelp('skillName')"
            >
              <a-input v-model:value="form.skillName" :maxlength="50" placeholder="如 退订处理" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-row :gutter="16">
          <a-col :span="8">
            <a-form-item label="技能类型" required>
              <a-select v-model:value="form.skillType" :options="SKILL_TYPE_OPTIONS" @change="onSkillTypeChange" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item
              label="技能编码"
              :required="isFunction"
              :validate-status="fieldStatus('skillCode')"
              :help="fieldHelp('skillCode')"
            >
              <a-input
                v-model:value="form.skillCode"
                :maxlength="50"
                placeholder="蛇形命名，如 query_order；工具型必填"
              />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" checked-children="启用" un-checked-children="停用" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item
          label="技能描述"
          required
          :validate-status="fieldStatus('description')"
          :help="fieldHelp('description')"
        >
          <a-textarea
            v-model:value="form.description"
            :rows="2"
            :maxlength="999"
            placeholder="工具型技能这是模型识别何时调用的关键依据，写清触发场景和能办成什么"
          />
        </a-form-item>

        <div class="section-title">触发条件</div>
        <div v-if="isFunction" class="section-tip">
          工具型技能由模型自主决定何时调用，不需要挂载点与条件。
        </div>
        <div v-else class="section-body">
          <a-row :gutter="16">
            <a-col :span="12">
              <a-form-item label="挂载点" required :validate-status="fieldStatus('hookPoint')" :help="fieldHelp('hookPoint')">
                <a-select v-model:value="form.hookPoint" :options="HOOK_POINT_OPTIONS" @change="ensureActionAllowed" />
              </a-form-item>
            </a-col>
            <a-col :span="12">
              <a-form-item label="链内顺序（越小越先执行）">
                <a-input-number class="xf-w-full" v-model:value="form.orderNo" :min="0" :max="99" />
              </a-form-item>
            </a-col>
          </a-row>
          <a-form-item label="规则组合" :validate-status="fieldStatus('condition')" :help="fieldHelp('condition')">
            <SkillRuleEditor :model="form.condition" />
          </a-form-item>
          <div class="section-tip">
            当前规则：{{ ruleSummary(form.condition) }}；同挂载点多条技能按链内顺序串行执行
          </div>
        </div>

        <div class="section-title">执行动作</div>
        <SkillActionEditor ref="actionRef" :model="form.action" :allowed="allowedActions" />
      </a-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <a-button @click="formVisible = false">取消</a-button>
          <a-button type="primary" :loading="formLoading" @click="submit">保存</a-button>
        </div>
      </template>
    </a-drawer>

    <a-modal
      v-model:open="simVisible"
      :title="`技能试跑 · ${simTarget?.skillName ?? ''}`"
      :confirm-loading="simLoading"
      :width="isMobile ? '100%' : 640"
      ok-text="开始试跑"
      cancel-text="关闭"
      @ok="submitSimulate"
    >
      <div class="section-tip">
        用样例会话数据评估触发条件，不执行动作、不发起呼叫。含「模型理解」规则的技能按未命中处理，最终以真实通话为准。
      </div>
      <a-form layout="vertical">
        <a-form-item label="模拟用户说的话">
          <a-textarea v-model:value="simForm.userText" :rows="3" placeholder="如 我要退订这个套餐" />
        </a-form-item>
        <a-form-item label="模拟 AI 上一轮回复（关键词识别 AI 时用）">
          <a-textarea v-model:value="simForm.botText" :rows="2" placeholder="留空表示当前轮没有 AI 文本" />
        </a-form-item>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="当前轮次">
              <a-input-number class="xf-w-full" v-model:value="simForm.turnSeq" :min="1" :max="999" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="已通话分钟数">
              <a-input-number class="xf-w-full" v-model:value="simForm.durationMinutes" :min="0" :max="1440" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item label="会话变量（JSON 对象，可选）">
          <a-textarea v-model:value="simForm.varsText" :rows="3" :placeholder="VAR_SAMPLE" />
        </a-form-item>
      </a-form>

      <a-alert
        v-if="simResult"
        :type="simResult.matched ? 'success' : 'warning'"
        show-icon
        :message="simResult.matched ? '条件命中：真实通话到这一步会执行该技能动作' : '条件未命中：真实通话到这一步不会触发'"
      >
        <template #description>
          <div class="sim-desc">
            <div v-if="simResult.ruleSummary.length">
              <b>规则：</b>
              <div v-for="(line, index) in simResult.ruleSummary" :key="index">· {{ line }}</div>
            </div>
            <div v-else>该技能没有配置触发条件。</div>
            <div v-if="simResult.note" class="sim-note">{{ simResult.note }}</div>
          </div>
        </template>
      </a-alert>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger);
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
