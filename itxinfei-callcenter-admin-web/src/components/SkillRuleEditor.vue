<script setup lang="ts">
import { DeleteOutlined, PlusOutlined } from '@ant-design/icons-vue'
import {
  MATCH_TYPE_OPTIONS,
  RULE_TYPE_OPTIONS,
  VARIABLE_OPERATOR_OPTIONS,
  type RuleConfig,
  type SkillRule,
  type SkillRuleType
} from '@/apis/agentSkill'

const props = defineProps<{ model: RuleConfig }>()

function defaults(type: SkillRuleType): SkillRule {
  switch (type) {
    case 'KEYWORD':
      return { type, role: ['user'], matchType: 1, keyword: [], regex: '' }
    case 'MODEL':
      return { type, prompt: '' }
    case 'ROUND':
      return { type, turns: [{ min: 1, max: null }] }
    case 'DURATION':
      return { type, min: 1, max: null }
    case 'TIME':
      return { type, timeSlots: [{ start: '09:00', end: '18:00' }] }
    case 'VARIABLE':
      return { type, logic: 'AND', conditions: [{ variableName: '', operator: '=', variableValue: '' }] }
    default:
      return { type }
  }
}

function addRule() {
  props.model.rules.push(defaults('KEYWORD'))
}

function removeRule(index: number) {
  props.model.rules.splice(index, 1)
}

function changeType(rule: SkillRule, type: SkillRuleType) {
  const next = defaults(type)
  Object.keys(rule).forEach((key) => delete (rule as unknown as Record<string, unknown>)[key])
  Object.assign(rule, next)
}

function addTurn(rule: SkillRule) {
  rule.turns = rule.turns ?? []
  rule.turns.push({ min: 1, max: null })
}

function addTimeSlot(rule: SkillRule) {
  rule.timeSlots = rule.timeSlots ?? []
  rule.timeSlots.push({ start: '09:00', end: '18:00' })
}

function addCondition(rule: SkillRule) {
  rule.conditions = rule.conditions ?? []
  rule.conditions.push({ variableName: '', operator: '=', variableValue: '' })
}
</script>

<template>
  <div class="rule-editor">
    <div class="rule-editor__head">
      <span class="rule-editor__label">规则组合</span>
      <a-radio-group v-model:value="model.logic" size="small" button-style="solid">
        <a-radio-button value="AND">全部命中 AND</a-radio-button>
        <a-radio-button value="OR">任一命中 OR</a-radio-button>
      </a-radio-group>
      <span class="rule-editor__tip">没有规则项时视为无条件触发</span>
      <a-button type="dashed" size="small" class="rule-editor__add" @click="addRule">
        <PlusOutlined />
        添加规则
      </a-button>
    </div>

    <div v-if="!model.rules.length" class="rule-editor__empty">当前无规则，技能在该挂载点每轮都会触发</div>

    <div v-for="(rule, index) in model.rules" :key="index" class="rule-card">
      <div class="rule-card__head">
        <a-select class="xf-w-150"
          :value="rule.type"
          size="small"

          :options="RULE_TYPE_OPTIONS"
          @change="(value: SkillRuleType) => changeType(rule, value)"
        />
        <a class="rule-card__remove" @click="removeRule(index)">
          <DeleteOutlined />
          移除
        </a>
      </div>

      <div v-if="rule.type === 'KEYWORD'" class="rule-card__body">
        <a-form-item label="识别角色" class="rule-item">
          <a-select v-model:value="rule.role" mode="multiple" size="small" placeholder="谁来命中">
            <a-select-option value="user">用户说话</a-select-option>
            <a-select-option value="ai">AI 说话</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="匹配方式" class="rule-item">
          <a-select v-model:value="rule.matchType" size="small" :options="MATCH_TYPE_OPTIONS" />
        </a-form-item>
        <a-form-item v-if="rule.matchType === 0" label="正则表达式" class="rule-item rule-item--wide">
          <a-input v-model:value="rule.regex" size="small" placeholder="如 退(款|货)" />
        </a-form-item>
        <a-form-item v-else label="关键词" class="rule-item rule-item--wide">
          <a-select class="xf-w-full"
            v-model:value="rule.keyword"
            mode="tags"
            size="small"
            placeholder="输入后回车"
            :token-separators="[',', '，']"

          />
        </a-form-item>
      </div>

      <div v-else-if="rule.type === 'MODEL'" class="rule-card__body">
        <a-form-item label="判定提示词" class="rule-item rule-item--wide">
          <a-textarea
            v-model:value="rule.prompt"
            :rows="2"
            :maxlength="999"
            placeholder="交给模型判断的语义条件，如 用户表达了退款诉求且带有不满情绪"
          />
        </a-form-item>
      </div>

      <div v-else-if="rule.type === 'ROUND'" class="rule-card__body">
        <div class="rule-list">
          <div v-for="(turn, turnIndex) in rule.turns" :key="turnIndex" class="rule-list__row">
            <span>第</span>
            <a-input-number class="xf-w-90" v-model:value="turn.min" :min="0" size="small" />
            <span>到</span>
            <a-input-number class="xf-w-90" v-model:value="turn.max" :min="0" size="small" placeholder="不限" />
            <span>轮</span>
            <a class="rule-list__remove" @click="rule.turns?.splice(turnIndex, 1)">移除</a>
          </div>
          <a-button type="dashed" size="small" @click="addTurn(rule)">
            <PlusOutlined />
            添加区间
          </a-button>
        </div>
      </div>

      <div v-else-if="rule.type === 'DURATION'" class="rule-card__body">
        <span>通话时长</span>
        <a-input-number class="xf-w-100" v-model:value="rule.min" :min="0" size="small" />
        <span>到</span>
        <a-input-number class="xf-w-100" v-model:value="rule.max" :min="0" size="small" placeholder="不限" />
        <span>分钟</span>
      </div>

      <div v-else-if="rule.type === 'TIME'" class="rule-card__body">
        <div class="rule-list">
          <div v-for="(slot, slotIndex) in rule.timeSlots" :key="slotIndex" class="rule-list__row">
            <a-input class="xf-w-100" v-model:value="slot.start" size="small" placeholder="09:00" />
            <span>至</span>
            <a-input class="xf-w-100" v-model:value="slot.end" size="small" placeholder="18:00" />
            <a class="rule-list__remove" @click="rule.timeSlots?.splice(slotIndex, 1)">移除</a>
          </div>
          <a-button type="dashed" size="small" @click="addTimeSlot(rule)">
            <PlusOutlined />
            添加时段
          </a-button>
        </div>
      </div>

      <div v-else-if="rule.type === 'VARIABLE'" class="rule-card__body rule-card__body--column">
        <div class="rule-list__row">
          <span>条件组合</span>
          <a-radio-group v-model:value="rule.logic" size="small">
            <a-radio value="AND">全部满足</a-radio>
            <a-radio value="OR">任一满足</a-radio>
          </a-radio-group>
        </div>
        <div v-for="(condition, condIndex) in rule.conditions" :key="condIndex" class="rule-list__row">
          <a-input class="xf-w-150" v-model:value="condition.variableName" size="small" placeholder="变量名" />
          <a-select class="xf-w-120" v-model:value="condition.operator" size="small" :options="VARIABLE_OPERATOR_OPTIONS" />
          <a-input class="xf-w-150" v-model:value="condition.variableValue" size="small" placeholder="变量值" />
          <a class="rule-list__remove" @click="rule.conditions?.splice(condIndex, 1)">移除</a>
        </div>
        <a-button type="dashed" size="small" @click="addCondition(rule)">
          <PlusOutlined />
          添加条件
        </a-button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
.rule-editor__head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap);
}

.rule-editor__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.rule-editor__tip {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.rule-editor__add {
  margin-left: auto;
}

.rule-editor__empty {
  padding: var(--xf-gap) var(--xf-gap);
  border: 1px dashed var(--xf-border);
  border-radius: var(--xf-radius-sm);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.rule-card {
  margin-bottom: var(--xf-gap);
  padding: var(--xf-gap) var(--xf-gap);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-surface);
}

.rule-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--xf-gap-xs);
}

.rule-card__remove {
  font-size: var(--xf-font-xs);
  color: var(--xf-danger);
}

.rule-card__body {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--xf-gap-xs) var(--xf-gap);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.rule-card__body--column {
  flex-direction: column;
  align-items: stretch;
}

.rule-item {
  margin-bottom: 0;
}

.rule-item--wide {
  flex: 1;
  min-width: 220px;
}

.rule-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  width: 100%;
}

.rule-list__row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--xf-gap-xs);
}

.rule-list__remove {
  font-size: var(--xf-font-xs);
  color: var(--xf-danger);
}
</style>
