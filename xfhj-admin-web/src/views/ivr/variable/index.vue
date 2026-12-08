<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { DeleteOutlined, PlusOutlined, QuestionCircleOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import {
  VARIABLE_METHOD_OPTIONS,
  VARIABLE_TYPE_LABELS,
  VARIABLE_TYPE_OPTIONS,
  changeAgentVariableStatus,
  createAgentVariable,
  getAgentVariable,
  pageAgentVariables,
  removeAgentVariable,
  updateAgentVariable,
  type VariableDetail,
  type VariableField,
  type VariablePayload,
  type VariableRow
} from '@/apis/variable'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「接口地址」（详情弹窗里有），其余各列定宽 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出变量列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有变量" */
const loadError = ref(false)
const list = ref<VariableRow[]>([])
const total = ref(0)
const PLACEHOLDER_TIP = '${变量ID.字段}'
const BUILTIN_TIP = '${phone} / ${callId} / ${agentId} / ${callType}'
const SAMPLE_PLACEHOLDER = '${107261456129000138.姓名}'
const FORMS_SAMPLE = '{"phone": "${phone}"}'
const URL_SAMPLE = 'https://api.example.com/user'
const query = reactive({
  name: '',
  status: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '变量名称', dataIndex: 'name', width: 140, ellipsis: true },
        { title: '请求方式', key: 'method', width: 90 },
        { title: '状态', key: 'status', width: 80 },
        { title: '创建时间', key: 'createTime', width: 140 },
        { title: '操作', key: 'action', width: 140 }
      ]
    : [
        { title: '变量名称', dataIndex: 'name', width: 140, ellipsis: true },
        { title: '接口地址', dataIndex: 'url', ellipsis: true },
        { title: '请求方式', key: 'method', width: 90 },
        { title: '状态', key: 'status', width: 80 },
        { title: '创建时间', key: 'createTime', width: 140 },
        { title: '操作', key: 'action', width: 150 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasFilter = computed(() => Boolean(query.name.trim()) || query.status !== undefined)

const emptyText = computed(() =>
  loadError.value
    ? '变量列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有变量，换个条件再试'
      : '还没有变量，先配一个能返回 JSON 的接口'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageAgentVariables({ ...query, name: query.name.trim() || undefined })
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
  query.name = ''
  query.status = undefined
  query.pageNum = 1
  fetchList()
}

function onTableChange(pag: { current?: number; pageSize?: number }) {
  query.pageNum = pag.current ?? 1
  query.pageSize = pag.pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

async function toggleStatus(record: VariableRow, checked: boolean) {
  try {
    await changeAgentVariableStatus(record.id, checked)
    record.status = checked
    message.success(checked ? '已启用，占位符开始取数' : '已停用，占位符直接使用「无」')
  } catch (e) {
    message.error(getErrorMessage(e))
    fetchList()
  }
}

function confirmRemove(record: VariableRow) {
  confirmAction({
    title: '删除变量',
    content: `确认删除变量「${record.name}」？删除后提示词里的 ${PLACEHOLDER_TIP} 占位符会渲染不出来，通话中统一显示「无」。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeAgentVariable(record.id)
        message.success('变量已删除')
        if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/** ---------------- 弹窗表单 ---------------- */
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const headersText = ref('')
const formsText = ref('')

const form = reactive({
  name: '',
  url: '',
  method: 'GET',
  status: false,
  fields: [] as VariableField[]
})

function newField(): VariableField {
  return { label: '', value: '', type: 'string' }
}

function resetForm() {
  form.name = ''
  form.url = ''
  form.method = 'GET'
  form.status = false
  form.fields = [newField()]
  headersText.value = ''
  formsText.value = ''
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

function applyDetail(detail: VariableDetail) {
  form.name = detail.name ?? ''
  form.url = detail.url ?? ''
  form.method = detail.method || 'GET'
  form.status = detail.status ?? false
  form.fields = (detail.variableInfo ?? []).map((item) => ({
    label: item.label ?? '',
    value: item.value ?? '',
    type: item.type || 'string'
  }))
  if (!form.fields.length) form.fields = [newField()]
  headersText.value = detail.headers && Object.keys(detail.headers).length ? JSON.stringify(detail.headers, null, 2) : ''
  formsText.value = detail.forms && Object.keys(detail.forms).length ? JSON.stringify(detail.forms, null, 2) : ''
}

async function openEdit(record: VariableRow) {
  editingId.value = record.id
  resetFieldErrors()
  resetForm()
  formVisible.value = true
  try {
    const res = await getAgentVariable(record.id)
    if (res.data) applyDetail(res.data)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function parseJsonObject(text: string, label: string): Record<string, unknown> {
  if (!text.trim()) return {}
  let parsed: unknown
  try {
    parsed = JSON.parse(text)
  } catch (e) {
    throw new Error(`${label} 不是合法 JSON`)
  }
  if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) {
    throw new Error(`${label} 必须是 JSON 对象，例如 {"key":"value"}`)
  }
  return parsed as Record<string, unknown>
}

function validateForm() {
  if (!form.name.trim()) return failField('name', '请填写变量名称')
  if (form.name.trim().length > 30) return failField('name', '变量名称不能超过 30 个字符')
  if (!form.url.trim()) return failField('url', '请填写接口地址')
  if (!/^https?:\/\/[^\s]+$/i.test(form.url.trim())) {
    return failField('url', '接口地址必须是 http(s) 地址，例如 https://api.example.com/user')
  }
  if (!form.fields.length) return failField('fields', '至少要定义一个变量字段')
  for (const field of form.fields) {
    if (!field.label.trim()) return failField('fields', '变量字段的标签不能为空')
    if (!field.value.trim())
      return failField('fields', `变量字段「${field.label}」的 JSON 路径不能为空，例如 data.name`)
    if (!field.type) return failField('fields', `变量字段「${field.label}」需要选择类型`)
  }
  try {
    parseJsonObject(headersText.value, '请求头')
  } catch (e) {
    return failField('headersText', getErrorMessage(e))
  }
  try {
    parseJsonObject(formsText.value, '请求参数')
  } catch (e) {
    return failField('formsText', getErrorMessage(e))
  }
  return true
}

async function submit() {
  if (!validateForm()) return
  resetFieldErrors()
  formLoading.value = true
  try {
    const payload: VariablePayload = {
      name: form.name.trim(),
      url: form.url.trim(),
      method: form.method,
      status: form.status,
      headers: parseJsonObject(headersText.value, '请求头') as Record<string, string>,
      forms: parseJsonObject(formsText.value, '请求参数'),
      variableInfo: form.fields.map((field) => ({
        label: field.label.trim(),
        value: field.value.trim(),
        type: field.type
      }))
    }
    if (editingId.value !== null) {
      payload.id = editingId.value
      await updateAgentVariable(payload)
      message.success('变量已更新')
    } else {
      await createAgentVariable(payload)
      message.success('变量已创建')
    }
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function addField() {
  form.fields.push(newField())
}

function removeField(index: number) {
  form.fields.splice(index, 1)
  if (!form.fields.length) form.fields.push(newField())
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span class="xf-help">
          <a-tooltip title="变量是「提示词取数」：配置一个第三方接口和字段映射，提示词里写 {{ PLACEHOLDER_TIP }}，通话前并发拉取并替换；取不到值统一显示「无」，不会让占位符被原样播报。">
            <a-button type="text" shape="circle" aria-label="变量说明"><QuestionCircleOutlined /></a-button>
          </a-tooltip>
        </span>
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">变量</span>
            <a-input class="xf-w-180" v-model:value="query.name" allow-clear placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-130"
              v-model:value="query.status"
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
            {{ isMobile ? '新建' : '新建变量' }}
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
          <template v-if="column.key === 'method'">
            <a-tag>{{ record.method }}</a-tag>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-switch :checked="record.status" size="small" @change="(checked: boolean) => toggleStatus(record, checked)" />
          </template>
          <template v-else-if="column.key === 'createTime'">{{ formatListTime(record.createTime) }}</template>
          <template v-else-if="column.key === 'action'">
            <div class="action-cell">
              <a @click="openEdit(record)">编辑</a>
              <a class="danger-link" @click="confirmRemove(record)">删除</a>
            </div>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建变量</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.name }}</div>
              <div class="xf-mcard__sub">{{ item.method }} · {{ item.status ? '已启用' : '已停用' }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>接口地址</span>
                <b class="ellipsis">{{ item.url }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>启用</span>
                <a-switch :checked="item.status" size="small" @change="(checked: boolean) => toggleStatus(item, checked)" />
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
        <MobilePager :page-num="query.pageNum" :page-size="query.pageSize" :total="total" @change="handleMobilePage" />
      </template>
    </div>

    <a-drawer
      v-model:open="formVisible"
      :title="editingId !== null ? '编辑变量' : '新建变量'"
      :width="isMobile ? '100%' : 720"
      destroy-on-close
    >
      <a-form layout="vertical">
        <div class="section-title">接口</div>
        <a-row :gutter="16">
          <a-col :span="10">
            <a-form-item
              label="变量名称"
              required
              :validate-status="fieldStatus('name')"
              :help="fieldHelp('name')"
            >
              <a-input v-model:value="form.name" :maxlength="30" placeholder="如 用户资料" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="请求方式" required>
              <a-select v-model:value="form.method" :options="VARIABLE_METHOD_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.status" checked-children="启用" un-checked-children="停用" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item
          label="接口地址"
          required
          :validate-status="fieldStatus('url')"
          :help="fieldHelp('url')"
        >
          <a-input v-model:value="form.url" :maxlength="599" :placeholder="URL_SAMPLE" />
        </a-form-item>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="请求头 JSON（可选）" :validate-status="fieldStatus('headersText')" :help="fieldHelp('headersText')">
              <a-textarea v-model:value="headersText" :rows="3" placeholder="&#123;&quot;Authorization&quot;: &quot;Bearer xxx&quot;&#125;" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="请求参数 JSON（可选）" :validate-status="fieldStatus('formsText')" :help="fieldHelp('formsText')">
              <a-textarea v-model:value="formsText" :rows="3" :placeholder="FORMS_SAMPLE" />
            </a-form-item>
          </a-col>
        </a-row>
        <div class="section-tip">
          请求头与请求参数的值支持内置占位符 {{ BUILTIN_TIP }}，请求前替换。
        </div>

        <div class="section-title">字段映射</div>
        <div class="section-tip">
          路径按接口返回的 JSON 写，例如 data.name；type 决定播报形态，date/datetime 会转成中文日期。
        </div>
        <a-form-item :validate-status="fieldStatus('fields')" :help="fieldHelp('fields')">
          <div v-for="(field, index) in form.fields" :key="index" class="field-row">
            <a-input class="xf-w-180" v-model:value="field.label" :maxlength="50" placeholder="字段标签，如 姓名" />
            <a-input class="xf-w-240" v-model:value="field.value" placeholder="JSON 路径，如 data.name" />
            <a-select class="xf-w-140" v-model:value="field.type" :options="VARIABLE_TYPE_OPTIONS" />
            <a-button type="text" danger @click="removeField(index)">
              <DeleteOutlined />
            </a-button>
          </div>
          <a-button type="dashed" block @click="addField">
            <PlusOutlined />
            添加字段
          </a-button>
        </a-form-item>

        <div class="section-tip placeholder-tip">
          提示词引用：{{ PLACEHOLDER_TIP }}，例如 {{ SAMPLE_PLACEHOLDER }}；类型标记：{{ form.fields.map((item) => VARIABLE_TYPE_LABELS[item.type] ?? item.type).join(' / ') || '未配置' }}
        </div>
      </a-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <a-button @click="formVisible = false">取消</a-button>
          <a-button type="primary" :loading="formLoading" @click="submit">保存</a-button>
        </div>
      </template>
    </a-drawer>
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

.section-tip {
  margin: 0 0 var(--xf-gap-md);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.field-row {
  display: flex;
  gap: var(--xf-gap-xs);
  align-items: center;
  margin-bottom: var(--xf-gap-xs);
}

.ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.placeholder-tip {
  margin-top: var(--xf-gap);
}

@media (max-width: 900px) {
  .field-row {
    flex-wrap: wrap;
  }
}
</style>
