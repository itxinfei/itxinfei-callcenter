<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { PlusOutlined, QuestionCircleOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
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

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '画像标题', dataIndex: 'title', width: 170, ellipsis: true },
        { title: '姓名占位符', key: 'name', width: 110, ellipsis: true },
        { title: '启用', key: 'enabled', width: 70 },
        { title: '操作', key: 'action', width: 170 }
      ]
    : [
        { title: '画像标题', dataIndex: 'title', width: 180, ellipsis: true },
        { title: '姓名占位符', key: 'name', ellipsis: true },
        { title: '启用', key: 'enabled' },
        { title: '创建时间', key: 'createTime' },
        { title: '操作', key: 'action', width: 190 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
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

function onTableChange(pag: { current?: number; pageSize?: number }) {
  query.pageNum = pag.current ?? 1
  query.pageSize = pag.pageSize ?? 20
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
          <a-tooltip title="画像模版是给模型的一段「用户信息」：在智能体提示词里写 {{ PROFILE_PLACEHOLDER }}，通话时整段替换成模版正文；正文里的 {{ FIELD_SAMPLE }} 会按变量取数渲染。姓名占位符命中后落到通话记录的用户画像姓名。">
            <a-button type="text" shape="circle" aria-label="画像说明"><QuestionCircleOutlined /></a-button>
          </a-tooltip>
        </span>
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">画像</span>
            <a-input class="xf-w-180" v-model:value="query.title" allow-clear placeholder="标题" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-130"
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
            {{ isMobile ? '新建' : '新建画像' }}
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
          <template v-if="column.key === 'name'">{{ record.name || '—' }}</template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch :checked="record.enabled" size="small" @change="(checked: boolean) => toggleEnabled(record, checked)" />
          </template>
          <template v-else-if="column.key === 'createTime'">{{ formatListTime(record.createTime) }}</template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="preview" @click="openPreview(record)">预览</a-menu-item>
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
              <a-button v-else type="primary" @click="openCreate">新建画像</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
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
                <a-switch :checked="item.enabled" size="small" @change="(checked: boolean) => toggleEnabled(item, checked)" />
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" @click="openEdit(item)">编辑</a-button>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a-button size="small">更多</a-button>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="preview" @click="openPreview(item)">预览</a-menu-item>
                    <a-menu-item key="remove" @click="confirmRemove(item)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </div>
          </template>
        </MobileCardList>
        <MobilePager :page-num="query.pageNum" :page-size="query.pageSize" :total="total" @change="handleMobilePage" />
      </template>
    </div>

    <a-modal
      v-model:open="formVisible"
      :title="editingId !== null ? '编辑画像模版' : '新建画像模版'"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="14">
            <a-form-item label="画像标题" required>
              <a-input v-model:value="form.title" :maxlength="150" placeholder="如 会员用户信息" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" checked-children="启用" un-checked-children="停用" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item label="姓名占位符（可选）">
          <a-input v-model:value="form.name" :maxlength="150" :placeholder="NAME_SAMPLE" />
        </a-form-item>
        <div class="section-tip">
          写成一个 ${...} 占位符，如 {{ NAME_SAMPLE }} 或 {{ FIELD_SAMPLE }}；通话时按变量取数，命中后写入通话记录的用户画像姓名。
        </div>
        <a-form-item label="画像模版正文" required>
          <a-textarea v-model:value="form.template" :rows="9" placeholder="## 用户信息（通话时按以下信息灵活沟通）&#10;姓名：${变量ID.姓名}&#10;等级：${变量ID.等级}" />
        </a-form-item>
        <div class="section-tip">
          正文里的占位符按变量配置渲染，取不到统一显示「无」；整段会替换掉提示词里的 {{ PROFILE_PLACEHOLDER }}。
        </div>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="previewVisible"
      :title="`渲染预览 · ${previewTarget?.title ?? ''}`"
      :confirm-loading="previewLoading"
      width="640px"
      ok-text="渲染"
      cancel-text="取消"
      @ok="submitPreview"
    >
      <div class="section-tip">
        用样例变量渲染当前模版正文，不改配置。没给值的占位符按运行期口径显示「无」，方便确认播报内容不会出现原始占位符。
      </div>
      <a-form layout="vertical">
        <a-form-item label="样例变量（JSON 对象，可选）">
          <a-textarea v-model:value="sampleText" :rows="4" :placeholder="SAMPLE_VARS" />
        </a-form-item>
      </a-form>
      <template v-if="previewResult">
        <a-alert
          v-if="previewResult.unresolved.length"
          type="warning"
          show-icon
          message="以下占位符没有提供样例值，已渲染为「无」"
          :description="previewResult.unresolved.join('、')"
        />
        <a-alert
          v-else
          type="success"
          show-icon
          message="所有占位符都已取到样例值"
        />
        <div class="preview-meta">
          引用占位符 {{ previewResult.placeholders.length }} 个
          <span v-if="previewResult.namePlaceholder"> · 姓名 {{ previewResult.namePlaceholder }} = {{ previewResult.nameValue || '无' }}</span>
        </div>
        <div class="preview-body">{{ previewResult.rendered }}</div>
      </template>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger, #dc2626);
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
