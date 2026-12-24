<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { Delete, Plus, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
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


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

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

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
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
          <el-tooltip content="变量是「提示词取数」：配置一个第三方接口和字段映射，提示词里写 {{ PLACEHOLDER_TIP }}，通话前并发拉取并替换；取不到值统一显示「无」，不会让占位符被原样播报。">
            <el-button type="text" circle aria-label="变量说明"><QuestionFilled /></el-button>
          </el-tooltip>
        </span>
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">变量</span>
            <el-input class="xf-w-180" v-model="query.name" clearable placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-130"
 v-model="query.status"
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
            {{ isMobile ? '新建' : '新建变量' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="变量名称" width="140" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="请求方式" width="90">
        <template #default="{ row }">
        <el-tag>{{ row.method }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-switch :model-value="row.status" size="small" @change="(checked: boolean) => toggleStatus(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="创建时间" width="140">
        <template #default="{ row }">
        {{ formatListTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="140">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="变量名称" width="140" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="url" label="接口地址" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="请求方式" width="90">
        <template #default="{ row }">
        <el-tag>{{ row.method }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态" width="80">
        <template #default="{ row }">
        <el-switch :model-value="row.status" size="small" @change="(checked: boolean) => toggleStatus(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="创建时间" width="140">
        <template #default="{ row }">
        {{ formatListTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建变量</el-button>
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
                <el-switch :model-value="item.status" size="small" @change="(checked: boolean) => toggleStatus(item, checked)" />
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

    <el-drawer
 v-model="formVisible"
      :title="editingId !== null ? '编辑变量' : '新建变量'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <div class="section-title">接口</div>
        <el-row :gutter="16">
          <el-col :span="10">
            <el-form-item
 label="变量名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" :maxlength="30" placeholder="如 用户资料" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="请求方式" required>
              <el-select v-model="form.method"  >
<el-option v-for="(opt, optIdx) in VARIABLE_METHOD_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="启用">
              <el-switch v-model="form.status" active-text="启用" inactive-text="停用" inline-prompt />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item
 label="接口地址"
 required
          
          :error="fieldHelp('url')"
        >
          <el-input v-model="form.url" :maxlength="599" :placeholder="URL_SAMPLE" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="请求头 JSON（可选）"  :error="fieldHelp('headersText')">
              <el-input type="textarea" v-model="headersText" :rows="3" placeholder="&#123;&quot;Authorization&quot;: &quot;Bearer xxx&quot;&#125;" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="请求参数 JSON（可选）"  :error="fieldHelp('formsText')">
              <el-input type="textarea" v-model="formsText" :rows="3" :placeholder="FORMS_SAMPLE" />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="section-tip">
          请求头与请求参数的值支持内置占位符 {{ BUILTIN_TIP }}，请求前替换。
        </div>

        <div class="section-title">字段映射</div>
        <div class="section-tip">
          路径按接口返回的 JSON 写，例如 data.name；type 决定播报形态，date/datetime 会转成中文日期。
        </div>
        <el-form-item  :error="fieldHelp('fields')">
          <div v-for="(field, index) in form.fields" :key="index" class="field-row">
            <el-input class="xf-w-180" v-model="field.label" :maxlength="50" placeholder="字段标签，如 姓名" />
            <el-input class="xf-w-240" v-model="field.value" placeholder="JSON 路径，如 data.name" />
            <el-select class="xf-w-140" v-model="field.type"  >
<el-option v-for="(opt, optIdx) in VARIABLE_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <el-button type="text" danger @click="removeField(index)">
              <Delete />
            </el-button>
          </div>
          <el-button @click="addField" class="xf-btn-dashed xf-w-full" >
            <Plus />
            添加字段
          </el-button>
        </el-form-item>

        <div class="section-tip placeholder-tip">
          提示词引用：{{ PLACEHOLDER_TIP }}，例如 {{ SAMPLE_PLACEHOLDER }}；类型标记：{{ form.fields.map((item) => VARIABLE_TYPE_LABELS[item.type] ?? item.type).join(' / ') || '未配置' }}
        </div>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </div>
      </template>
    </el-drawer>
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
