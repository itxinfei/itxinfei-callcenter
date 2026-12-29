<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  KB_GATE_LOGIC_OPTIONS,
  KB_SEARCH_MODE_OPTIONS,
  KB_SOURCE_OPTIONS,
  KB_TRIGGER_TYPE_OPTIONS,
  createKnowledge,
  getKnowledge,
  updateKnowledge,
  type KnowledgeDetail,
  type KnowledgePayload,
  type KnowledgeRow,
  type KbSearchConfig,
  type KbTriggerConfig,
  type KbTriggerType
} from '@/apis/knowledge'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import XfTagsInput from '@/components/XfTagsInput.vue'
import { useFieldErrors } from '@/composables/useFieldErrors'

/* 弹层统一 open + update:open；保存成功后通知父页刷新列表 */
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ saved: [] }>()

defineProps<{
  isMobile: boolean
  agentOptions: Array<{ label: string; value: Id }>
}>()

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

defineExpose({ openCreate, openEdit })

const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive({
  agentId: undefined as Id | undefined,
  name: '',
  code: '',
  description: '',
  triggerType: 'interceptor' as KbTriggerType,
  source: 1 as number,
  searchMode: 'hybrid' as string,
  similarity: 0.5,
  topNumber: 5,
  enabled: true,
  gateLogic: 'OR',
  keywords: [] as string[],
  questionMarkers: [] as string[],
  stopwords: [] as string[],
  excludePatterns: [] as string[],
  minLength: 2 as number | undefined,
  turnMin: undefined as number | undefined,
  turnMax: undefined as number | undefined,
  workspaceId: 'default',
  knowledgeId: '',
  systemKbId: '',
  url: '',
  method: 'POST',
  queryParamName: 'query',
  resultPath: '',
  titleField: 'title',
  contentField: 'content',
  scoreField: 'score',
  timeoutMs: 3000 as number | undefined,
  headersText: '',
  extraBodyText: ''
})

const isInterceptor = computed(() => form.triggerType === 'interceptor')
const isMaxKB = computed(() => form.source === 1)
const isCustom = computed(() => form.source === 99)
const isSystem = computed(() => form.source === 0)

function resetForm() {
  form.agentId = undefined
  form.name = ''
  form.code = ''
  form.description = ''
  form.triggerType = 'interceptor'
  form.source = 1
  form.searchMode = 'hybrid'
  form.similarity = 0.5
  form.topNumber = 5
  form.enabled = true
  form.gateLogic = 'OR'
  form.keywords = []
  form.questionMarkers = []
  form.stopwords = []
  form.excludePatterns = []
  form.minLength = 2
  form.turnMin = undefined
  form.turnMax = undefined
  form.workspaceId = 'default'
  form.knowledgeId = ''
  form.systemKbId = ''
  form.url = ''
  form.method = 'POST'
  form.queryParamName = 'query'
  form.resultPath = ''
  form.titleField = 'title'
  form.contentField = 'content'
  form.scoreField = 'score'
  form.timeoutMs = 3000
  form.headersText = ''
  form.extraBodyText = ''
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  open.value = true
}

function applyDetail(detail: KnowledgeDetail) {
  form.agentId = detail.agentId
  form.name = detail.name ?? ''
  form.code = detail.code ?? ''
  form.description = detail.description ?? ''
  form.triggerType = detail.triggerType ?? 'interceptor'
  form.source = Number(detail.source ?? 1)
  form.searchMode = detail.searchMode ?? 'hybrid'
  form.similarity = Number(detail.similarity ?? 0.5)
  form.topNumber = Number(detail.topNumber ?? 5)
  form.enabled = detail.enabled ?? true

  const trigger = detail.triggerConfig
  if (trigger) {
    form.gateLogic = trigger.logic ?? 'OR'
    form.keywords = trigger.keywords ?? []
    form.questionMarkers = trigger.questionMarkers ?? []
    form.stopwords = trigger.stopwords ?? []
    form.excludePatterns = trigger.excludePatterns ?? []
    form.minLength = trigger.minLength
    form.turnMin = trigger.turnMin
    form.turnMax = trigger.turnMax
  }

  const search = detail.searchConfig
  if (search) {
    form.workspaceId = search.workspaceId ?? 'default'
    form.knowledgeId = search.knowledgeId ?? ''
    form.systemKbId = search.systemKbId ?? ''
    form.url = search.url ?? ''
    form.method = search.method ?? 'POST'
    form.queryParamName = search.queryParamName ?? 'query'
    form.resultPath = search.resultPath ?? ''
    form.titleField = search.titleField ?? 'title'
    form.contentField = search.contentField ?? 'content'
    form.scoreField = search.scoreField ?? 'score'
    form.timeoutMs = search.timeoutMs ?? 3000
    form.headersText = search.headers ? JSON.stringify(search.headers, null, 2) : ''
    form.extraBodyText = search.extraBody ? JSON.stringify(search.extraBody, null, 2) : ''
  }
}

async function openEdit(record: KnowledgeRow) {
  if (record.id === undefined) return
  editingId.value = record.id
  resetFieldErrors()
  resetForm()
  open.value = true
  try {
    const res = await getKnowledge(record.id)
    if (res.data) applyDetail(res.data)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function parseJson(text: string, label: string): { value?: unknown; error?: string } {
  if (!text.trim()) return {}
  try {
    return { value: JSON.parse(text) }
  } catch (e) {
    return { error: `${label}不是合法 JSON` }
  }
}

function validateForm(): boolean {
  if (!form.agentId) return failField('agentId', '请选择所属智能体')
  if (!form.name.trim()) return failField('name', '请填写知识库名称')
  if (!form.description.trim()) {
    return failField('description', '请填写知识库描述（工具调用时模型靠它判断何时检索）')
  }
  if (form.triggerType === 'function') {
    if (!form.code.trim()) return failField('code', '工具调用方式必须填写知识库编码')
    if (!/^[a-z][a-z0-9_]{0,63}$/.test(form.code.trim())) {
      return failField('code', '知识库编码只能用蛇形命名，如 kb_refund')
    }
  } else if (form.code.trim() && !/^[a-z][a-z0-9_]{0,63}$/.test(form.code.trim())) {
    return failField('code', '知识库编码只能用蛇形命名，如 kb_refund')
  }
  if (form.triggerType === 'interceptor' && !form.keywords.length && !form.questionMarkers.length) {
    return failField('keywords', '门控规则至少填一条领域关键词或疑问词，否则永远不命中')
  }
  if (form.source === 1 && !form.knowledgeId.trim()) {
    return failField('knowledgeId', 'MaxKB 来源需要填写知识库 UUID')
  }
  if (form.source === 99 && !form.url.trim()) {
    return failField('url', '自定义来源需要填写检索接口地址')
  }
  if (form.similarity === undefined || form.similarity < 0 || form.similarity > 2) {
    return failField('similarity', '检索阈值需在 0-2 之间')
  }
  if (!form.topNumber || form.topNumber < 1 || form.topNumber > 20) {
    return failField('topNumber', '检索片段数需在 1-20 之间')
  }
  return false
}

function buildSearchConfig(): KbSearchConfig | null {
  if (isSystem.value) {
    return form.systemKbId.trim() ? { systemKbId: form.systemKbId.trim() } : null
  }
  if (isMaxKB.value) {
    return {
      workspaceId: form.workspaceId.trim() || 'default',
      knowledgeId: form.knowledgeId.trim()
    }
  }
  const headers = parseJson(form.headersText, '请求头')
  const extraBody = parseJson(form.extraBodyText, '附加请求体')
  if (headers.error || extraBody.error) throw new Error(headers.error || extraBody.error)
  return {
    url: form.url.trim(),
    method: form.method,
    queryParamName: form.queryParamName.trim() || 'query',
    resultPath: form.resultPath.trim() || undefined,
    titleField: form.titleField.trim() || 'title',
    contentField: form.contentField.trim() || 'content',
    scoreField: form.scoreField.trim() || 'score',
    timeoutMs: form.timeoutMs,
    headers: (headers.value as Record<string, string>) ?? undefined,
    extraBody: extraBody.value ? JSON.stringify(extraBody.value) : undefined
  }
}

function buildTriggerConfig(): KbTriggerConfig | null {
  if (!isInterceptor.value) return null
  return {
    logic: form.gateLogic,
    keywords: form.keywords.map((item) => item.trim()).filter(Boolean),
    questionMarkers: form.questionMarkers.map((item) => item.trim()).filter(Boolean),
    stopwords: form.stopwords.map((item) => item.trim()).filter(Boolean),
    excludePatterns: form.excludePatterns.map((item) => item.trim()).filter(Boolean),
    minLength: form.minLength,
    turnMin: form.turnMin,
    turnMax: form.turnMax
  }
}

async function submit() {
  resetFieldErrors()
  if (validateForm()) return
  formLoading.value = true
  try {
    const payload: KnowledgePayload = {
      agentId: form.agentId,
      code: form.code.trim() || undefined,
      name: form.name.trim(),
      description: form.description.trim(),
      triggerType: form.triggerType,
      source: form.source,
      searchMode: form.searchMode,
      similarity: Number(form.similarity),
      topNumber: Number(form.topNumber),
      enabled: form.enabled,
      searchConfig: buildSearchConfig(),
      triggerConfig: buildTriggerConfig()
    }
    if (editingId.value !== null) {
      payload.id = editingId.value
      await updateKnowledge(payload)
      message.success('知识库已更新，新会话生效')
    } else {
      await createKnowledge(payload)
      message.success('知识库已创建')
    }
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
      :title="editingId !== null ? '编辑知识库' : '新建知识库'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <div class="section-title">基本信息</div>
        <el-row :gutter="16">
          <el-col :xs="24" :md="12">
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
          <el-col :xs="24" :md="12">
            <el-form-item
 label="知识库名称"
 required

              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" :maxlength="100" placeholder="如 退换货政策" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="24" :md="12">
            <el-form-item
 label="知识库编码"
              :required="form.triggerType === 'function'"

              :error="fieldHelp('code')"
            >
              <el-input
 v-model="form.code"
                :maxlength="64"
 placeholder="蛇形命名，如 kb_refund；工具调用时必填"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" inline-prompt />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item
 label="知识库描述"
 required

          :error="fieldHelp('description')"
        >
          <el-input type="textarea"
 v-model="form.description"
            :rows="3"
            :maxlength="999"
 placeholder="说明知识范围与适用场景，工具调用时模型靠它判断何时检索"
          />
        </el-form-item>

        <div class="section-title">触发与门控</div>
        <el-form-item label="触发通道" required>
          <el-radio-group v-model="form.triggerType" type="button">
            <el-radio-button v-for="item in KB_TRIGGER_TYPE_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>
        <div v-if="isInterceptor" class="section-body">
          <el-form-item label="门控组合逻辑">
            <el-select class="xf-w-200" v-model="form.gateLogic"  >
<el-option v-for="(opt, optIdx) in KB_GATE_LOGIC_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </el-form-item>
          <el-form-item
 label="领域关键词"
 required

            :error="fieldHelp('keywords')"
          >
            <xf-tags-input
              v-model="form.keywords"
              class="xf-w-full"
              placeholder="输入后按逗号或回车添加，如 退换、退款、运费"
            />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="疑问词">
                <xf-tags-input
                  v-model="form.questionMarkers"
                  class="xf-w-full"
                  placeholder="输入后按逗号或回车添加，如 怎么、能不能、多久"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="停用词">
                <xf-tags-input
                  v-model="form.stopwords"
                  class="xf-w-full"
                  placeholder="输入后按逗号或回车添加；出现即不触发，如 你好、谢谢"
                />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="排除正则">
            <xf-tags-input
              v-model="form.excludePatterns"
              class="xf-w-full"
              placeholder="输入后按逗号或回车添加；命中即跳过，如 转人工、投诉"
            />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="最短实质长度">
                <el-input-number class="xf-w-full" v-model="form.minLength" :min="1" :max="50" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="轮次窗口下界">
                <el-input-number class="xf-w-full" v-model="form.turnMin" :min="0" placeholder="可不填" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="轮次窗口上界">
                <el-input-number class="xf-w-full" v-model="form.turnMax" :min="0" placeholder="可不填" />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
        <div v-else class="section-tip">
          工具调用方式不给门控规则：模型会在每轮按 description 自行判断是否调用，门控留空即可。
        </div>

        <div class="section-title">来源与检索配置</div>
        <el-form-item label="知识库来源" required>
          <el-radio-group v-model="form.source">
            <el-radio v-for="item in KB_SOURCE_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>

        <div v-if="isSystem" class="section-body">
          <el-form-item label="系统知识库标识">
            <el-input v-model="form.systemKbId" placeholder="内置知识库标识，可留空" />
          </el-form-item>
        </div>

        <div v-else-if="isMaxKB" class="section-body">
          <el-row :gutter="16">
            <el-col :span="10">
              <el-form-item label="工作空间">
                <el-input v-model="form.workspaceId" placeholder="留空默认 default" />
              </el-form-item>
            </el-col>
            <el-col :span="14">
              <el-form-item
 label="知识库 UUID"
 required

                :error="fieldHelp('knowledgeId')"
              >
                <el-input v-model="form.knowledgeId" placeholder="MaxKB 知识库 UUID" />
              </el-form-item>
            </el-col>
          </el-row>
        </div>

        <div v-else class="section-body">
          <el-form-item
 label="检索接口地址"
 required

            :error="fieldHelp('url')"
          >
            <el-input v-model="form.url" placeholder="http 或 https 开头，POST 时作为检索入口" />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="请求方式">
                <el-select v-model="form.method"  >
<el-option v-for="(opt, optIdx) in [{ label: 'POST', value: 'POST' }, { label: 'GET', value: 'GET' }]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="问题参数名">
                <el-input v-model="form.queryParamName" placeholder="默认 query" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="超时毫秒">
                <el-input-number class="xf-w-full" v-model="form.timeoutMs" :min="500" :max="10000" :step="500" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="结果路径">
                <el-input v-model="form.resultPath" placeholder="如 data.records，可留空" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="标题字段">
                <el-input v-model="form.titleField" placeholder="默认 title" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="正文字段">
                <el-input v-model="form.contentField" placeholder="默认 content" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="得分字段">
                <el-input v-model="form.scoreField" placeholder="默认 score" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="请求头 JSON">
                <el-input type="textarea" v-model="form.headersText" :rows="2" placeholder="可选，如鉴权头" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="附加请求体 JSON">
                <el-input type="textarea" v-model="form.extraBodyText" :rows="2" placeholder="可选，合并进 POST body" />
              </el-form-item>
            </el-col>
          </el-row>
        </div>

        <div class="section-title">检索参数</div>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="检索方式" required>
              <el-select v-model="form.searchMode"  >
<el-option v-for="(opt, optIdx) in KB_SEARCH_MODE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="相似度阈值"
 required

              :error="fieldHelp('similarity')"
            >
              <el-input-number class="xf-w-full" v-model="form.similarity" :min="0" :max="2" :step="0.01" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="返回片段数"
 required

              :error="fieldHelp('topNumber')"
            >
              <el-input-number class="xf-w-full" v-model="form.topNumber" :min="1" :max="20" />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="section-tip">阈值低于该值视为未命中，交给模型自答；混合检索综合得分可大于 1，所以上限留到 2。</div>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="open = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </div>
      </template>
    </el-drawer>
</template>

<style scoped lang="less">
@import './knowledge-section.less';
</style>
