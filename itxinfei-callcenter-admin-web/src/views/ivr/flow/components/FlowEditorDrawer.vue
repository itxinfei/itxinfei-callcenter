<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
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
import FlowNodeTypeDialog from './FlowNodeTypeDialog.vue'
import FlowMetaForm from './FlowMetaForm.vue'
import FlowNodeListPane from './FlowNodeListPane.vue'
import FlowNodeDetail from './FlowNodeDetail.vue'
import FlowJsonPanel from './FlowJsonPanel.vue'
import FlowEditorFooter from './FlowEditorFooter.vue'
import { fieldSchemas, nodeTypes, type EditorNode, type FieldSchema } from './flow-shared'

/* 弹层统一 open + update:open；保存完成后通知父页刷新列表 */
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ saved: [] }>()

defineProps<{ isMobile: boolean }>()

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
      <div class="xf-spin-box" v-loading="editorLoading">
        <FlowMetaForm :meta="meta" />

        <el-tabs v-model="activeTab" type="card">
          <el-tab-pane name="design" label="节点编排">
            <div class="flow-editor">
              <FlowNodeListPane
                :nodes="nodes"
                :selected-index="selectedIndex"
                :node-types="nodeTypes"
                :missing-start="missingStart"
                @add-start="addStartNode"
                @add-node="addNode"
                @select="selectNode"
                @move="moveNode"
                @remove="removeNode"
              />
              <FlowNodeDetail
                :selected-node="selectedNode"
                :current-type-label="currentTypeLabel"
                :is-branch-node="isBranchNode"
                :current-fields="currentFields"
                :next-node-options="nextNodeOptions"
                v-model:extension-json="extensionJson"
                @blur-extension="applyExtensionJson"
              />
            </div>
          </el-tab-pane>

          <el-tab-pane name="json" label="JSON 源码">
            <FlowJsonPanel v-model:json-text="jsonText" />
          </el-tab-pane>
        </el-tabs>
      </div>

      <template #footer>
        <FlowEditorFooter :saving="saving" @cancel="open = false" @save="saveFlow" />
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

.flow-editor {
  display: flex;
  gap: var(--xf-gap-md);
  align-items: stretch;
  min-height: 460px;
}

@media (max-width: 767px) {
  .flow-editor {
    flex-direction: column;
  }
}
</style>
