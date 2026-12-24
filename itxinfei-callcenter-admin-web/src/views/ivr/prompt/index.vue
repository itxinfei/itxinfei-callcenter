<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  Plus,
  Search
} from '@element-plus/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  createPrompt,
  getPrompt,
  pagePrompts,
  removePrompt,
  updatePrompt,
  type AiPrompt,
  type AiPromptListItem
} from '@/apis/prompt'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { formatListTime } from '@/utils/time'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
const loading = ref(false)
/** 接口失败不当作「还没有提示词」 */
const loadError = ref(false)
const list = ref<AiPromptListItem[]>([])
const total = ref(0)
const query = reactive({
  contextKey: '',
  note: '',
  pageNum: 1,
  pageSize: 20
})

/* 列宽预算：1280 视口侧栏展开时内容区约 940px，五列合计 876 <= 它 */
const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

const hasFilter = computed(
  () => Boolean(query.contextKey.trim()) || Boolean(query.note.trim())
)

const emptyText = computed(() =>
  loadError.value
    ? '提示词暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有提示词，换个条件再试'
      : '还没有提示词，新增一条让 IVR 或智能体按你的规则工作'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pagePrompts({
      ...query,
      contextKey: query.contextKey.trim() || undefined,
      note: query.note.trim() || undefined
    })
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
  query.contextKey = ''
  query.note = ''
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

/* ------------------------------------------------------------------ 新增 / 编辑 */

const formOpen = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive({
  contextKey: '',
  content: '',
  note: ''
})

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  form.contextKey = ''
  form.content = ''
  form.note = ''
  formOpen.value = true
}

async function openEdit(record: AiPromptListItem) {
  // 列表只带摘要，编辑要拿全文
  resetFieldErrors()
  try {
    const res = await getPrompt(record.id as Id)
    const detail: AiPrompt = res.data
    editingId.value = record.id ?? null
    form.contextKey = detail.contextKey ?? ''
    form.content = detail.content ?? ''
    form.note = detail.note ?? ''
    formOpen.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

watch(
  () => formOpen.value,
  (value) => {
    if (!value) return
    if (editingId.value === null) {
      form.contextKey = ''
      form.content = ''
      form.note = ''
    }
  }
)

function validateForm() {
  if (!form.contextKey.trim()) return failField('contextKey', '请填写提示词KEY')
  if (!/^[A-Z0-9_]+$/.test(form.contextKey.trim()))
    return failField('contextKey', 'KEY 只能是大写字母、数字与下划线')
  if (!form.content.trim()) return failField('content', '请填写提示词内容')
  return true
}

async function submitForm() {
  if (!validateForm()) return
  resetFieldErrors()
  formLoading.value = true
  try {
    const payload = {
      contextKey: form.contextKey.trim(),
      content: form.content.trim(),
      note: form.note.trim() || undefined
    }
    if (editingId.value === null) {
      await createPrompt(payload)
      message.success('提示词已保存，运行期按 KEY 实时读取')
    } else {
      await updatePrompt({ ...payload, id: editingId.value })
      message.success('提示词已更新')
    }
    formOpen.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: AiPromptListItem) {
  confirmAction({
    title: '删除提示词',
    content: `确认删除「${record.contextKey}」？引用它的功能会取不到内容而失效。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removePrompt(record.id as Id)
        message.success('提示词已删除')
        if (list.value.length === 1 && query.pageNum > 1) {
          query.pageNum -= 1
        }
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">KEY</span>
          <el-input
 class="xf-w-170"
 v-model="query.contextKey"
 clearable
 placeholder="模糊搜索"
          />
        </div>
        <div class="xf-field">
          <span class="xf-field__label">备注</span>
          <el-input class="xf-w-170" v-model="query.note" clearable placeholder="模糊搜索" />
        </div>
        <el-button type="primary" @click="search">
          <Search />
          查询
        </el-button>
        <el-button @click="resetQuery">重置</el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新增' : '新增提示词' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column prop="contextKey" label="提示词KEY" width="220" show-overflow-tooltip>
        </el-table-column>
        <el-table-column prop="contentSummary" label="内容摘要" show-overflow-tooltip>
        </el-table-column>
        <el-table-column prop="note" label="备注" width="180" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.note || '—' }}
        </template>
        </el-table-column>
        <el-table-column label="更新时间" width="150">
        <template #default="{ row }">
        {{ formatListTime(row.updateTime) }}
        </template>
        </el-table-column>
        <el-table-column label="操作" width="126">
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
        <el-button v-else type="primary" @click="openCreate">新增提示词</el-button>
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
              <div class="xf-mcard__title" :title="item.contextKey">{{ item.contextKey }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>摘要</span>
                <b class="prompt-summary">{{ item.contentSummary || '—' }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>备注</span>
                <b>{{ item.note || '—' }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>更新时间</span>
                <b>{{ formatListTime(item.updateTime) }}</b>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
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

    <el-dialog
 v-model="formOpen"
      :title="editingId === null ? '新增提示词' : '编辑提示词'"
 width="640px"
 destroy-on-close
      
    >
      <el-form label-position="top">
        <el-form-item label="提示词KEY" required  :error="fieldHelp('contextKey')">
          <el-input
 v-model="form.contextKey"
            :disabled="editingId !== null"
 placeholder="如 INTENT_SYSTEM_PROMPT（大写字母、数字、下划线）"
 clearable
          />
          <div class="form-hint">
            运行期按这个 KEY 取内容；已被引用的 KEY 不建议改名，会导致原功能取不到内容。
          </div>
        </el-form-item>
        <el-form-item label="提示词内容" required  :error="fieldHelp('content')">
          <el-input type="textarea"
 v-model="form.content"
            :autosize="{ minRows: 8, maxRows: 20 }"
 placeholder="支持 {变量} 占位符，由调用方替换"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input type="textarea"
 v-model="form.note"
            :autosize="{ minRows: 2, maxRows: 4 }"
 placeholder="用在哪、有哪些占位符"
          />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="formOpen = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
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

.form-hint {
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.prompt-summary {
  word-break: break-all;
  text-align: right;
}
</style>
