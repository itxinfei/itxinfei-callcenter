<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { ArrowDown, ArrowUp, Delete, Plus } from '@element-plus/icons-vue'
import {
  createIvrFlow,
  getIvrFlow,
  updateIvrFlow,
  type IvrFlowDetail,
  type IvrFlowItem,
  type IvrFlowSave
} from '@/apis/ivrFlow'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import { xfTagType } from '@/consts/status'
import FlowNodeTypeDialog from './FlowNodeTypeDialog.vue'

/* 弹层统一 open + update:open；保存完成后通知父页刷新列表 */
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ saved: [] }>()

defineProps<{ isMobile: boolean }>()

type EditorNode = Record<string, any>

interface FieldSchema {
  key: string
  label: string
  kind?: 'text' | 'textarea' | 'number' | 'switch' | 'select'
  options?: Array<{ label: string; value: string | number }>
  placeholder?: string
  rows?: number
}

const editorLoading = ref(false)
const saving = ref(false)
const editingId = ref<Id | null>(null)
const activeTab = ref<'design' | 'json'>('design')
const nodes = ref<EditorNode[]>([])
const selectedIndex = ref(0)
const jsonText = ref('')
const nodeModalOpen = ref(false)
const newNodeType = ref('answer')

const meta = reactive({
  routeCode: '',
  routeName: '',
  callingReg: '',
  calledReg: '',
  process: 1,
  type: 1,
  priority: 0,
  status: true
})

const nodeTypes = [
  { value: 'answer', label: '放音问答' },
  { value: 'received', label: '收音节点' },
  { value: 'condition', label: '条件判断' },
  { value: 'intention', label: '意图识别' },
  { value: 'maxKB', label: '智能体问答' },
  { value: 'transfer', label: '转人工' },
  { value: 'say', label: '播放语音' },
  { value: 'service', label: 'HTTP 接口' },
  { value: 'script', label: '脚本' },
  { value: 'variable-assign', label: '变量赋值' },
  { value: 'extract', label: '参数提取' },
  { value: 'sentiment', label: '情绪识别' },
  { value: 'sms', label: '发送短信' },
  { value: 'childNodes', label: '子流程' },
  { value: 'hangup', label: '挂机' }
]

const fieldSchemas: Record<string, FieldSchema[]> = {
  start: [
    { key: 'asr', label: 'ASR 模型', placeholder: '语音识别模型 ID' },
    { key: 'tts', label: 'TTS 模型', placeholder: '语音合成模型 ID' }
  ],
  answer: [
    { key: 'jqrask', label: '询问语', kind: 'textarea', rows: 3, placeholder: '支持变量与 SPEL 表达式' },
    { key: 'silenceDuration', label: '静默时长（秒）', kind: 'number' },
    { key: 'silenceSay', label: '静默提示语', kind: 'textarea', rows: 2 }
  ],
  received: [
    { key: 'jqrask', label: '收音提示语', kind: 'textarea', rows: 3 },
    { key: 'end', label: '结束按键', placeholder: '默认 #' }
  ],
  say: [
    { key: 'play', label: '播放内容', kind: 'textarea', rows: 3, placeholder: '支持 TTS 文本或变量' },
    { key: 'result', label: '返回结果', placeholder: 'SPEL 表达式，可空' }
  ],
  maxKB: [
    { key: 'agent', label: '智能体 ID', placeholder: '选择智能体编码或 ID' },
    { key: 'issue', label: '提问内容', kind: 'textarea', rows: 3, placeholder: '${last_msg}' },
    { key: 'failResult', label: '失败兜底', kind: 'textarea', rows: 2 },
    { key: 'reChat', label: '允许重新对话', kind: 'switch' }
  ],
  transfer: [
    { key: 'queueName', label: '队列名称', placeholder: '例如 tenant1_queue' },
    { key: 'ringTime', label: '响铃超时（秒）', kind: 'number' },
    { key: 'startAnswer', label: '转接提示语', kind: 'textarea', rows: 2 }
  ],
  hangup: [{ key: 'message', label: '挂机语', kind: 'textarea', rows: 2 }],
  sms: [
    { key: 'smsCode', label: '短信模板编码' },
    { key: 'phone', label: '手机号表达式', placeholder: '${phone}' }
  ],
  service: [
    { key: 'method', label: '请求方式', kind: 'select', options: [
      { label: 'GET', value: 'GET' },
      { label: 'POST', value: 'POST' },
      { label: 'PUT', value: 'PUT' },
      { label: 'DELETE', value: 'DELETE' }
    ] },
    { key: 'url', label: '请求地址', placeholder: 'https://...' },
    { key: 'result', label: '结果键名' },
    { key: 'playWait', label: '等待提示语', kind: 'textarea', rows: 2 }
  ],
  script: [
    { key: 'scriptType', label: '脚本类型', placeholder: 'groovy / javascript' },
    { key: 'script', label: '脚本内容', kind: 'textarea', rows: 5 }
  ],
  childNodes: [
    { key: 'issue', label: '用户问题', kind: 'textarea', rows: 2 },
    { key: 'intentCode', label: '子流程编码' },
    { key: 'intentName', label: '子流程名称' }
  ],
  intention: [
    { key: 'question', label: '识别问题', kind: 'textarea', rows: 2, placeholder: '${last_msg}' },
    { key: 'history', label: '历史上下文', kind: 'textarea', rows: 2 }
  ],
  condition: [],
  'variable-assign': [
    { key: 'variables', label: '变量列表（JSON）', kind: 'textarea', rows: 5, placeholder: '[{"key":"var","val":"#last_msg"}]' }
  ],
  extract: [
    { key: 'text', label: '原始文本', placeholder: '${last_msg}' },
    { key: 'keys', label: '提取参数（JSON）', kind: 'textarea', rows: 5, placeholder: '{"姓名":"客户姓名"}' }
  ],
  sentiment: [
    { key: 'model', label: '情绪模型' },
    { key: 'message', label: '判断语句', kind: 'textarea', rows: 3 }
  ]
}

const BRANCH_TYPES = ['condition', 'intention', 'transfer', 'sentiment']
const COMMON_KEYS = ['name', 'code', 'type', 'x', 'y', 'width', 'height', 'showNode', 'edge', 'nextNode']

const selectedNode = computed(() => nodes.value[selectedIndex.value])
const missingStart = computed(() => nodes.value.length > 0 && !hasStart())
const currentFields = computed<FieldSchema[]>(() => fieldSchemas[selectedNode.value?.type ?? ''] ?? [])
const currentTypeLabel = computed(() => nodeTypes.find((item) => item.value === selectedNode.value?.type)?.label ?? '节点')
const isBranchNode = computed(() => BRANCH_TYPES.includes(selectedNode.value?.type ?? ''))
const nextNodeOptions = computed(() => [
  { label: '结束流程', value: 'end' },
  ...nodes.value
    .filter((node, index) => index !== selectedIndex.value && node.code)
    .map((node) => ({ label: `${node.name || '未命名'}（${node.code}）`, value: String(node.code) }))
])

const extensionJson = ref('')

watch(selectedIndex, () => {
  syncExtensionJson()
}, { immediate: true })

watch(activeTab, (tab) => {
  if (tab === 'json') {
    jsonText.value = JSON.stringify(nodes.value, null, 2)
  }
})

function syncExtensionJson() {
  const node = selectedNode.value
  if (!node) {
    extensionJson.value = ''
    return
  }
  const schemaKeys = new Set([...COMMON_KEYS, ...(fieldSchemas[node.type] ?? []).map((item) => item.key)])
  const rest: Record<string, unknown> = {}
  Object.keys(node).forEach((key) => {
    if (!schemaKeys.has(key)) rest[key] = node[key]
  })
  extensionJson.value = JSON.stringify(rest, null, 2)
}

function applyExtensionJson() {
  if (!selectedNode.value || !extensionJson.value.trim()) return true
  try {
    const rest = JSON.parse(extensionJson.value) as Record<string, unknown>
    Object.keys(rest).forEach((key) => {
      if (!COMMON_KEYS.includes(key)) selectedNode.value[key] = rest[key]
    })
    return true
  } catch {
    message.warning('扩展参数不是合法 JSON')
    return false
  }
}

function generateCode() {
  return `N${Date.now().toString(36).toUpperCase()}${Math.floor(Math.random() * 1000)}`
}

function hasStart() {
  return nodes.value.some((node) => node.type === 'start')
}

function addStartNode() {
  const node: EditorNode = {
    name: '开始',
    code: generateCode(),
    type: 'start',
    nextNode: 'end',
    x: 0,
    y: 0,
    showNode: true
  }
  const first = nodes.value[0]
  if (first?.code) {
    node.nextNode = String(first.code)
  }
  nodes.value.unshift(node)
  selectedIndex.value = 0
  syncExtensionJson()
  message.success('开始节点已添加')
}

function defaultNode(type: string, code: string): EditorNode {
  const base: EditorNode = {
    name: nodeTypes.find((item) => item.value === type)?.label ?? '节点',
    code,
    type,
    nextNode: 'end',
    x: 80,
    y: nodes.value.length * 160,
    showNode: true
  }
  if (type === 'answer' || type === 'received') base.jqrask = ''
  if (type === 'say') base.play = ''
  if (type === 'maxKB') {
    base.agent = ''
    base.issue = '${last_msg}'
    base.failResult = ''
    base.reChat = false
  }
  if (type === 'transfer') {
    base.queueName = ''
    base.ringTime = 10
    base.through = { nextNode: 'end' }
    base.unThrough = { nextNode: 'end' }
  }
  if (type === 'condition') base.conditions = [{ index: 0, condition: '', result: '', nextNode: 'end' }]
  if (type === 'intention') base.intents = [{ code: 'other', description: '其他意图', nextNode: 'end' }]
  if (type === 'variable-assign') base.variables = []
  if (type === 'sms') base.params = {}
  return base
}

function addNode() {
  if (!hasStart()) {
    message.warning('请先添加开始节点')
    return
  }
  newNodeType.value = 'answer'
  nodeModalOpen.value = true
}

function confirmAddNode() {
  const node = defaultNode(newNodeType.value, generateCode())
  const previous = nodes.value[nodes.value.length - 1]
  if (previous && 'nextNode' in previous && (!previous.nextNode || previous.nextNode === 'end')) {
    previous.nextNode = node.code
  }
  nodes.value.push(node)
  selectedIndex.value = nodes.value.length - 1
  nodeModalOpen.value = false
  syncExtensionJson()
  message.success('节点已添加，请补充下一节点')
}

function selectNode(index: number) {
  if (!applyExtensionJson()) return
  selectedIndex.value = index
}

function moveNode(index: number, offset: number) {
  const target = index + offset
  if (target < 0 || target >= nodes.value.length) return
  if (nodes.value[index].type === 'start' || nodes.value[target].type === 'start') {
    message.warning('开始节点位置固定在最前')
    return
  }
  const temp = nodes.value[index]
  nodes.value[index] = nodes.value[target]
  nodes.value[target] = temp
  if (selectedIndex.value === index) selectedIndex.value = target
  else if (selectedIndex.value === target) selectedIndex.value = index
}

function replaceRefs(value: unknown, deletedCode: string): unknown {
  if (typeof value === 'string') return value === deletedCode ? 'end' : value
  if (Array.isArray(value)) return value.map((item) => replaceRefs(item, deletedCode))
  if (value && typeof value === 'object') {
    const result: Record<string, unknown> = {}
    Object.keys(value as Record<string, unknown>).forEach((key) => {
      result[key] = replaceRefs((value as Record<string, unknown>)[key], deletedCode)
    })
    return result
  }
  return value
}

function removeNode(index: number) {
  const node = nodes.value[index]
  if (node.type === 'start') {
    message.warning('开始节点不可删除')
    return
  }
  confirmAction({
    title: '删除节点',
    content: `确认删除「${node.name || '未命名'}」？指向它的连线会自动改到结束流程。`,
    okText: '删除',
    okType: 'danger',
    onOk() {
      const deletedCode = String(node.code)
      const remaining = nodes.value.filter((_, i) => i !== index)
      nodes.value = remaining.map((item) => replaceRefs(item, deletedCode) as EditorNode)
      selectedIndex.value = Math.min(index, nodes.value.length - 1)
      syncExtensionJson()
    }
  })
}

function loadDetail(detail: IvrFlowDetail) {
  meta.routeCode = detail.routeCode
  meta.routeName = detail.routeName
  meta.callingReg = detail.callingReg ?? ''
  meta.calledReg = detail.calledReg ?? ''
  meta.process = detail.process ?? 1
  meta.type = detail.type ?? 1
  meta.priority = detail.priority ?? 0
  meta.status = detail.status !== false
  nodes.value = (detail.flow ?? []).map((node) => ({ ...node }))
  selectedIndex.value = 0
  activeTab.value = 'design'
  syncExtensionJson()
  jsonText.value = JSON.stringify(nodes.value, null, 2)
}

async function openCreate() {
  editingId.value = null
  editorLoading.value = false
  meta.routeCode = ''
  meta.routeName = ''
  meta.callingReg = ''
  meta.calledReg = ''
  meta.process = 1
  meta.type = 1
  meta.priority = 0
  meta.status = true
  nodes.value = []
  selectedIndex.value = 0
  activeTab.value = 'design'
  open.value = true
  addStartNode()
}

async function openEdit(record: IvrFlowItem) {
  editingId.value = record.id
  open.value = true
  editorLoading.value = true
  try {
    const res = await getIvrFlow(record.id)
    loadDetail(res.data)
  } catch (e) {
    message.error(getErrorMessage(e))
    open.value = false
  } finally {
    editorLoading.value = false
  }
}

function readNodesFromTab(): EditorNode[] {
  if (activeTab.value === 'json') {
    try {
      const parsed = JSON.parse(jsonText.value) as EditorNode[]
      if (!Array.isArray(parsed)) throw new Error('flow')
      return parsed
    } catch {
      message.warning('JSON 源码必须是节点数组')
      return []
    }
  }
  if (!applyExtensionJson()) return []
  return nodes.value
}

function validateFlow(flow: EditorNode[]) {
  if (flow.length < 2) return '流程至少需要开始节点和一个业务节点'
  const codes = new Set<string>()
  let startCount = 0
  for (const node of flow) {
    const code = String(node.code ?? '').trim()
    const name = String(node.name ?? '').trim()
    const type = String(node.type ?? '').trim()
    if (!code) return '存在节点编码为空'
    if (!name) return `节点 ${code} 缺少名称`
    if (!type) return `节点 ${code} 缺少类型`
    if (codes.has(code)) return `节点编码重复：${code}`
    codes.add(code)
    if (type === 'start') startCount++
  }
  if (startCount !== 1) return '流程必须且只能有一个开始节点'
  const refs: string[] = []
  const collect = (value: unknown) => {
    if (Array.isArray(value)) value.forEach(collect)
    else if (value && typeof value === 'object') {
      Object.keys(value as Record<string, unknown>).forEach((key) => {
        const item = (value as Record<string, unknown>)[key]
        if (key === 'nextNode' && typeof item === 'string' && item) refs.push(item)
        else collect(item)
      })
    }
  }
  flow.forEach(collect)
  for (const ref of refs) {
    if (ref !== 'end' && !codes.has(ref)) return `存在指向不存在节点的连线：${ref}`
  }
  return ''
}

async function saveFlow() {
  const flow = readNodesFromTab()
  if (!flow.length) return
  const flowError = validateFlow(flow)
  if (flowError) {
    message.warning(flowError)
    return
  }
  if (!meta.routeCode.trim() || !meta.routeName.trim()) {
    message.warning('路由编码和名称不能为空')
    return
  }
  saving.value = true
  try {
    const payload: IvrFlowSave = {
      routeCode: meta.routeCode.trim(),
      routeName: meta.routeName.trim(),
      callingReg: meta.callingReg.trim() || undefined,
      calledReg: meta.calledReg.trim() || undefined,
      process: meta.process,
      type: meta.type,
      priority: Number(meta.priority) || 0,
      status: meta.status,
      flow
    }
    if (editingId.value) {
      payload.id = editingId.value
      await updateIvrFlow(payload)
      message.success('流程已保存')
    } else {
      await createIvrFlow(payload)
      message.success('流程已创建')
    }
    open.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    saving.value = false
  }
}

defineExpose({ openCreate, openEdit })
</script>

<template>
    <el-drawer
 v-model="open"
      :title="editingId ? '编排流程' : '新建流程'"
      :size="isMobile ? '100%' : 'min(1180px, 96vw)'"
    >
      <div class="xf-spin-box"  v-loading="editorLoading">
        <el-form label-position="top" class="meta-form">
          <el-row :gutter="12">
            <el-col :xs="24" :md="6">
              <el-form-item label="路由编码" required>
                <el-input v-model="meta.routeCode" placeholder="字母/数字/_/-，2-30 位" :maxlength="30" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="路由名称" required>
                <el-input v-model="meta.routeName" placeholder="例如：售后咨询主流程" :maxlength="30" />
              </el-form-item>
            </el-col>
            <el-col :xs="12" :md="5">
              <el-form-item label="流程类型">
                <el-select v-model="meta.process">
                  <el-option :value="1">呼入</el-option>
                  <el-option :value="2">呼出</el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xs="12" :md="5">
              <el-form-item label="配置类型">
                <el-select v-model="meta.type">
                  <el-option :value="1">主流程</el-option>
                  <el-option :value="2">子流程</el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xs="8" :md="4">
              <el-form-item label="优先级">
                <el-input-number class="xf-w-full" v-model="meta.priority" :min="0" :max="10" />
              </el-form-item>
            </el-col>
            <el-col :xs="8" :md="5">
              <el-form-item label="状态">
                <el-switch v-model="meta.status" active-text="启用" inactive-text="停用" inline-prompt />
              </el-form-item>
            </el-col>
            <el-col :xs="8" :md="7">
              <el-form-item label="主叫正则">
                <el-input v-model="meta.callingReg" placeholder="最多 10 位，可空" :maxlength="10" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="被叫正则">
                <el-input v-model="meta.calledReg" placeholder="最多 10 位，可空" :maxlength="10" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>

        <el-tabs v-model:active-key="activeTab" type="card">
          <el-tab-pane name="design" label="节点编排">
            <div class="flow-editor">
              <div class="flow-editor__list">
                <div class="flow-editor__list-head">
                  <span>节点顺序</span>
                  <el-space>
                    <el-button v-if="missingStart" size="small" danger @click="addStartNode">补开始节点</el-button>
                    <el-button size="small" type="primary" @click="addNode">
                      <Plus />
                      加节点
                    </el-button>
                  </el-space>
                </div>
                <el-alert
 v-if="missingStart"
 type="warning"
 show-icon
 title="该历史流程缺少开始节点，运行期不会执行。请补一个开始节点并指向第一个业务节点。"
 class="xf-mb-xs"
                />
                <div class="node-list">
                  <template v-for="(node, index) in nodes" :key="node.code">
                    <div
 class="node-item"
                      :class="{ active: index === selectedIndex, start: node.type === 'start' }"
                      @click="selectNode(index)"
                    >
                      <div class="node-item__index">{{ index + 1 }}</div>
                      <div class="node-item__main">
                        <div class="node-item__name">{{ node.name || '未命名节点' }}</div>
                        <div class="node-item__meta">{{ nodeTypes.find((item) => item.value === node.type)?.label }} · {{ node.code }}</div>
                      </div>
                      <div class="node-item__ops" @click.stop>
                        <el-button type="text" size="small" :disabled="index === 0" @click="moveNode(index, -1)">
                          <ArrowUp />
                        </el-button>
                        <el-button type="text" size="small" :disabled="index === nodes.length - 1" @click="moveNode(index, 1)">
                          <ArrowDown />
                        </el-button>
                        <el-button type="text" size="small" danger :disabled="node.type === 'start'" @click="removeNode(index)">
                          <Delete />
                        </el-button>
                      </div>
                    </div>
                    <div v-if="index < nodes.length - 1" class="node-connector"></div>
                  </template>
                  <EmptyState v-if="!nodes.length" description="先添加开始节点" />
                </div>
              </div>

              <div class="flow-editor__detail">
                <template v-if="selectedNode">
                  <div class="detail-head">
                    <div>
                      <div class="detail-title">{{ selectedNode.name || '未命名节点' }}</div>
                      <div class="detail-sub">{{ currentTypeLabel }} · {{ selectedNode.code }}</div>
                    </div>
                    <el-tag :type="xfTagType(selectedNode.type === 'start' ? 'blue' : 'green')">{{ selectedNode.type }}</el-tag>
                  </div>
                  <el-form label-position="top">
                    <el-row :gutter="12">
                      <el-col :span="12">
                        <el-form-item label="节点名称">
                          <el-input v-model="selectedNode.name" :maxlength="50" />
                        </el-form-item>
                      </el-col>
                      <el-col :span="12">
                        <el-form-item label="节点编码">
                          <el-input v-model="selectedNode.code" :maxlength="64" />
                        </el-form-item>
                      </el-col>
                    </el-row>
                    <el-form-item v-if="!isBranchNode" label="下一节点">
                      <el-select v-model="selectedNode.nextNode"  filterable  >
<el-option v-for="(opt, optIdx) in nextNodeOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
                    </el-form-item>
                    <template v-else>
                      <el-form-item label="分支连线">
                        <div class="branch-hint">
                          条件、意图、转接等分支节点的下一节点写在下方参数 JSON 的 nextNode 字段里，目标节点编码必须在流程中存在，结束填 end。
                        </div>
                      </el-form-item>
                    </template>

                    <template v-for="field in currentFields" :key="field.key">
                      <el-form-item :label="field.label">
                        <el-switch v-if="field.kind === 'switch'" v-model="selectedNode[field.key]" />
                        <el-input-number class="xf-w-200"
 v-else-if="field.kind === 'number'"
 v-model="selectedNode[field.key]"

                        />
                        <el-select
 v-else-if="field.kind === 'select'"
 v-model="selectedNode[field.key]"
                          
                        >
<el-option v-for="(opt, optIdx) in field.options" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
                        <el-input type="textarea"
 v-else-if="field.kind === 'textarea'"
 v-model="selectedNode[field.key]"
                          :rows="field.rows ?? 3"
                          :placeholder="field.placeholder"
                        />
                        <el-input v-else v-model="selectedNode[field.key]" :placeholder="field.placeholder" />
                      </el-form-item>
                    </template>

                    <el-form-item label="扩展参数（JSON）">
                      <el-input type="textarea"
 v-model="extensionJson"
                        :rows="6"
 placeholder='{"playMusic":true}'
                        @blur="applyExtensionJson"
                      />
                      <div class="field-hint">保留画布坐标、分支条件、HTTP headers 等未在上方表单展示的字段。</div>
                    </el-form-item>
                  </el-form>
                </template>
                <EmptyState v-else description="从左侧选择一个节点开始编辑" />
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane name="json" label="JSON 源码">
            <div class="json-panel">
              <div class="json-panel__hint">
                直接编辑完整节点数组，适合批量修改或粘贴历史流程。保存前会校验开始节点、编码唯一和连线目标。
              </div>
              <el-input type="textarea" v-model="jsonText" :rows="24" class="json-input" spellcheck="false" />
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>

      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="open = false">取消</el-button>
          <el-button v-permission="'CALL_ROUTER_CONFIG'" type="primary" :loading="saving" @click="saveFlow">保存流程</el-button>
        </div>
      </template>
    </el-drawer>

    <FlowNodeTypeDialog
      v-model:open="nodeModalOpen"
      v-model:new-node-type="newNodeType"
      :node-types="nodeTypes"
      :confirm-add-node="confirmAddNode"
    />
</template>

<style scoped lang="less">
@import './flow-shared.less';

.meta-form {
  padding: var(--xf-gap) var(--xf-gap-md) 0;
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  margin-bottom: var(--xf-gap);
}

.flow-editor {
  display: flex;
  gap: var(--xf-gap-md);
  align-items: stretch;
  min-height: 460px;
}

.flow-editor__list {
  width: 320px;
  flex: none;
  border-right: 1px solid var(--xf-border);
  padding-right: var(--xf-gap-md);
}

.flow-editor__list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--xf-gap);
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.node-list {
  max-height: 560px;
  overflow-y: auto;
  padding-right: var(--xf-gap-2xs);
}

.node-item {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  padding: var(--xf-gap);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  cursor: pointer;
  background: var(--xf-surface);
  transition: border-color 0.2s, box-shadow 0.2s;
}

.node-item.active {
  border-color: var(--xf-primary);
  box-shadow: var(--xf-focus-ring);
}

.node-item.start {
  background: var(--xf-primary-tint);
}

.node-item__index {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--xf-bg);
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}

.node-item__main {
  flex: 1;
  min-width: 0;
}

.node-item__name {
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.node-item__meta {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.node-item__ops {
  display: flex;
  gap: 0;
}

.node-connector {
  width: 1px;
  height: 16px;
  margin-left: var(--xf-gap-lg);
  background: var(--xf-border);
}

.flow-editor__detail {
  flex: 1;
  min-width: 0;
  padding: 0 var(--xf-gap-2xs);
  max-height: 620px;
  overflow-y: auto;
}

.detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--xf-gap-md);
}

.detail-title {
  font-size: var(--xf-font-md);
  font-weight: 600;
}

.detail-sub {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.branch-hint,
.field-hint {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
  line-height: 1.7;
}

.json-panel__hint {
  margin-bottom: var(--xf-gap);
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.json-input {
  font-family: 'JetBrains Mono', Consolas, monospace;
  font-size: var(--xf-font-sm);
}

@media (max-width: 767px) {
  .flow-editor {
    flex-direction: column;
  }

  .flow-editor__list {
    width: 100%;
    border-right: none;
    border-bottom: 1px solid var(--xf-border);
    padding-right: 0;
    padding-bottom: var(--xf-gap);
  }

  .node-list {
    max-height: 260px;
  }
}
</style>
