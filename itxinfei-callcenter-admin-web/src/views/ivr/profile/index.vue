<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { Plus, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
import {
  changeAgentProfileEnabled,
  createAgentProfile,
  getAgentProfile,
  pageAgentProfiles,
  previewAgentProfile,
  removeAgentProfile,
  updateAgentProfile,
  type ProfilePayload,
  type ProfilePreviewResult,
  type ProfileRow
} from '@/apis/profile'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：标题与占位符加省略号并定宽，其余列收紧 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出画像列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有画像模版" */
const loadError = ref(false)
const list = ref<ProfileRow[]>([])
const total = ref(0)
const query = reactive({
  title: '',
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const PROFILE_PLACEHOLDER = '${用户画像.模版ID.名称}'
const NAME_SAMPLE = '${phone}'
const FIELD_SAMPLE = '${变量ID.字段}'
const SAMPLE_VARS = '{"107261456129000138.姓名": "张三", "phone": "13800000000"}'


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

const hasFilter = computed(() => Boolean(query.title.trim()) || query.enabled !== undefined)

const emptyText = computed(() =>
  loadError.value
    ? '画像模版暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有画像模版，换个条件再试'
      : '还没有画像模版，先建一个带用户信息的提示词片段'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageAgentProfiles({ ...query, title: query.title.trim() || undefined })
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
  query.title = ''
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

async function toggleEnabled(record: ProfileRow, checked: boolean) {
  try {
    await changeAgentProfileEnabled(record.id, checked)
    record.enabled = checked
    message.success(checked ? '已启用，新通话可命中该画像' : '已停用，新通话不再命中该画像')
  } catch (e) {
    message.error(getErrorMessage(e))
    fetchList()
  }
}

function confirmRemove(record: ProfileRow) {
  confirmAction({
    title: '删除画像模版',
    content: `确认删除画像模版「${record.title}」？删除后提示词里的画像占位符会被替换成空串，通话中不再带出用户信息。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeAgentProfile(record.id)
        message.success('画像模版已删除')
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
const form = reactive({
  title: '',
  template: '',
  name: '',
  enabled: true
})

function resetForm() {
  form.title = ''
  form.template = ''
  form.name = ''
  form.enabled = true
}

function openCreate() {
  editingId.value = null
  resetForm()
  formVisible.value = true
}

function applyDetail(detail: ProfileRow) {
  form.title = detail.title ?? ''
  form.template = detail.template ?? ''
  form.name = detail.name ?? ''
  form.enabled = detail.enabled ?? true
}

async function openEdit(record: ProfileRow) {
  editingId.value = record.id
  resetForm()
  formVisible.value = true
  try {
    const res = await getAgentProfile(record.id)
    if (res.data) applyDetail(res.data)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function validateForm(): string {
  if (!form.title.trim()) return '请填写画像标题'
  if (form.title.trim().length > 150) return '画像标题不能超过 150 个字符'
  if (!form.template.trim()) return '画像模版正文不能为空，否则占位符会被替换成空串'
  if (form.template.length > 10000) return '画像模版正文不能超过 10000 个字符'
  const name = form.name.trim()
  if (name && !/^\$\{[^}]+}$/.test(name)) return '姓名占位符必须写成 ${...}，例如 ${变量ID.姓名} 或 ${phone}'
  return ''
}

async function submit() {
  const error = validateForm()
  if (error) {
    message.warning(error)
    return
  }
  formLoading.value = true
  try {
    const payload: ProfilePayload = {
      title: form.title.trim(),
      template: form.template.trim(),
      name: form.name.trim() || undefined,
      enabled: form.enabled
    }
    if (editingId.value !== null) {
      payload.id = editingId.value
      await updateAgentProfile(payload)
      message.success('画像模版已更新')
    } else {
      await createAgentProfile(payload)
      message.success('画像模版已创建')
    }
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

/** ---------------- 渲染预览 ---------------- */
const previewVisible = ref(false)
const previewLoading = ref(false)
const previewTarget = ref<ProfileRow | null>(null)
const sampleText = ref('')
const previewResult = ref<ProfilePreviewResult | null>(null)

function openPreview(record: ProfileRow) {
  previewTarget.value = record
  sampleText.value = ''
  previewResult.value = null
  previewVisible.value = true
}

async function submitPreview() {
  if (!previewTarget.value) return
  let variables: Record<string, unknown> | undefined
  if (sampleText.value.trim()) {
    try {
      const parsed = JSON.parse(sampleText.value)
      if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) {
        message.warning('样例变量需是 JSON 对象，例如 {"变量ID.姓名": "张三"}')
        return
      }
      variables = parsed as Record<string, unknown>
    } catch {
      message.warning('样例变量不是合法 JSON，请检查格式')
      return
    }
  }
  previewLoading.value = true
  try {
    const res = await previewAgentProfile(previewTarget.value.id, variables)
    previewResult.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    previewLoading.value = false
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span class="xf-help">
          <el-tooltip content="画像模版是给模型的一段「用户信息」：在智能体提示词里写 {{ PROFILE_PLACEHOLDER }}，通话时整段替换成模版正文；正文里的 {{ FIELD_SAMPLE }} 会按变量取数渲染。姓名占位符命中后落到通话记录的用户画像姓名。">
            <el-button type="text" circle aria-label="画像说明"><QuestionFilled /></el-button>
          </el-tooltip>
        </span>
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">画像</span>
            <el-input class="xf-w-180" v-model="query.title" clearable placeholder="标题" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-130"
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
            {{ isMobile ? '新建' : '新建画像' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="title" label="画像标题" width="170" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="姓名占位符" width="110" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.name || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="70">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="preview" @click="openPreview(row)">预览</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="title" label="画像标题" width="180" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="姓名占位符" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.name || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="创建时间">
        <template #default="{ row }">
        {{ formatListTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="190">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="preview" @click="openPreview(row)">预览</el-dropdown-item>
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
        <el-button v-else type="primary" @click="openCreate">新建画像</el-button>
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
              <div class="xf-mcard__title">{{ item.title }}</div>
              <div class="xf-mcard__sub">{{ item.enabled ? '已启用' : '已停用' }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>姓名占位符</span>
                <b>{{ item.name || '—' }}</b>
              </div>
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
                    <el-dropdown-item key="preview" @click="openPreview(item)">预览</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
        <MobilePager :page-num="query.pageNum" :page-size="query.pageSize" :total="total" @change="handleMobilePage" />
      </template>
    </div>

    <el-dialog
 v-model="formVisible"
      :title="editingId !== null ? '编辑画像模版' : '新建画像模版'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="14">
            <el-form-item label="画像标题" required>
              <el-input v-model="form.title" :maxlength="150" placeholder="如 会员用户信息" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" inline-prompt />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="姓名占位符（可选）">
          <el-input v-model="form.name" :maxlength="150" :placeholder="NAME_SAMPLE" />
        </el-form-item>
        <div class="section-tip">
          写成一个 ${...} 占位符，如 {{ NAME_SAMPLE }} 或 {{ FIELD_SAMPLE }}；通话时按变量取数，命中后写入通话记录的用户画像姓名。
        </div>
        <el-form-item label="画像模版正文" required>
          <el-input type="textarea" v-model="form.template" :rows="9" placeholder="## 用户信息（通话时按以下信息灵活沟通）&#10;姓名：${变量ID.姓名}&#10;等级：${变量ID.等级}" />
        </el-form-item>
        <div class="section-tip">
          正文里的占位符按变量配置渲染，取不到统一显示「无」；整段会替换掉提示词里的 {{ PROFILE_PLACEHOLDER }}。
        </div>
      </el-form>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="previewVisible"
         
     :title="`渲染预览 · ${previewTarget?.title ?? ''}`"
 width="640px"
      
      
      
    >
      <div class="section-tip">
        用样例变量渲染当前模版正文，不改配置。没给值的占位符按运行期口径显示「无」，方便确认播报内容不会出现原始占位符。
      </div>
      <el-form label-position="top">
        <el-form-item label="样例变量（JSON 对象，可选）">
          <el-input type="textarea" v-model="sampleText" :rows="4" :placeholder="SAMPLE_VARS" />
        </el-form-item>
      </el-form>
      <template v-if="previewResult">
        <el-alert
 v-if="previewResult.unresolved.length"
 type="warning"
 show-icon
 title="以下占位符没有提供样例值，已渲染为「无」"
          :description="previewResult.unresolved.join('、')"
        />
        <el-alert
 v-else
 type="success"
 show-icon
 title="所有占位符都已取到样例值"
        />
        <div class="preview-meta">
          引用占位符 {{ previewResult.placeholders.length }} 个
          <span v-if="previewResult.namePlaceholder"> · 姓名 {{ previewResult.namePlaceholder }} = {{ previewResult.nameValue || '无' }}</span>
        </div>
        <div class="preview-body">{{ previewResult.rendered }}</div>
      </template>
    <template #footer>
          <el-button @click="previewVisible = false">取消</el-button>
          <el-button type="primary" :loading="previewLoading" @click="submitPreview">渲染</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger, #dc2626);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.section-tip {
  margin: 0 0 var(--xf-gap-md);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.preview-meta {
  margin: var(--xf-gap) 0 var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.preview-body {
  max-height: 320px;
  overflow-y: auto;
  padding: var(--xf-gap) var(--xf-gap);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
  font-size: var(--xf-font-xs);
  line-height: 20px;
  color: var(--xf-text-1);
  white-space: pre-wrap;
}
</style>
