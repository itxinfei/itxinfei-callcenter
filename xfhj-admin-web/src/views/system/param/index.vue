<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import {
  DeleteOutlined,
  EditOutlined,
  PlusOutlined,
  ReloadOutlined
} from '@ant-design/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  addParam,
  deleteParams,
  getParam,
  pageParams,
  updateParam,
  type SystemParam
} from '@/apis/systemParam'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
const loading = ref(false)
/** 接口失败不当作「还没有参数」 */
const loadError = ref(false)
const list = ref<SystemParam[]>([])
const total = ref(0)
const query = reactive({
  code: '',
  name: '',
  value: '',
  pageNum: 1,
  pageSize: 20
})

/* 列宽预算：1280 视口侧栏展开时内容区约 940px，六列合计 886 <= 它 */
const columns = [
  { title: '参数编码', dataIndex: 'code', width: 210, ellipsis: true },
  { title: '参数名称', dataIndex: 'name', width: 150, ellipsis: true },
  { title: '参数值', dataIndex: 'value', ellipsis: true },
  { title: '备注', dataIndex: 'note', width: 170, ellipsis: true },
  { title: '操作', key: 'action', width: 126 }
]

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasFilter = computed(
  () =>
    Boolean(query.code.trim()) ||
    Boolean(query.name.trim()) ||
    Boolean(query.value.trim())
)

const emptyText = computed(() =>
  loadError.value
    ? '系统参数暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有参数，换个条件再试'
      : '还没有系统参数，新增一条给代码读取'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageParams({
      ...query,
      code: query.code.trim() || undefined,
      name: query.name.trim() || undefined,
      value: query.value.trim() || undefined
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
  query.code = ''
  query.name = ''
  query.value = ''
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

/* ------------------------------------------------------------------ 新增 / 编辑 */

const formOpen = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive({
  code: '',
  name: '',
  value: '',
  note: ''
})

function openCreate() {
  editingId.value = null
  form.code = ''
  form.name = ''
  form.value = ''
  form.note = ''
  formOpen.value = true
}

async function openEdit(record: SystemParam) {
  try {
    const res = await getParam(record.id as Id)
    const detail: SystemParam = res.data
    editingId.value = record.id ?? null
    form.code = detail.code ?? ''
    form.name = detail.name ?? ''
    form.value = detail.value ?? ''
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
      form.code = ''
      form.name = ''
      form.value = ''
      form.note = ''
    }
  }
)

function validateForm() {
  if (!form.code.trim()) return '请填写参数编码'
  if (!form.name.trim()) return '请填写参数名称'
  if (!form.value.trim()) return '请填写参数值'
  return ''
}

async function submitForm() {
  const error = validateForm()
  if (error) {
    message.warning(error)
    return
  }
  formLoading.value = true
  try {
    const payload = {
      code: form.code.trim(),
      name: form.name.trim(),
      value: form.value.trim(),
      note: form.note.trim() || undefined
    }
    if (editingId.value === null) {
      await addParam(payload)
      message.success('参数已保存')
    } else {
      await updateParam({ ...payload, id: editingId.value })
      message.success('参数已更新，代码下次读取即生效')
    }
    formOpen.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: SystemParam) {
  confirmAction({
    title: '删除系统参数',
    content: `确认删除「${record.name}」？代码里按 ${record.code} 读取的逻辑会拿到空值。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteParams(String(record.id))
        message.success('参数已删除')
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
          <span class="xf-field__label">编码</span>
          <a-input class="xf-w-150" v-model:value="query.code" allow-clear placeholder="精确匹配" />
        </div>
        <div class="xf-field">
          <span class="xf-field__label">名称</span>
          <a-input class="xf-w-150" v-model:value="query.name" allow-clear placeholder="精确匹配" />
        </div>
        <div class="xf-field">
          <span class="xf-field__label">值</span>
          <a-input class="xf-w-150" v-model:value="query.value" allow-clear placeholder="精确匹配" />
        </div>
        <a-button type="primary" @click="search">
          <ReloadOutlined />
          查询
        </a-button>
        <a-button @click="resetQuery">重置</a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新增' : '新增参数' }}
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
          <template v-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">
                <EditOutlined />
                编辑
              </a>
              <a class="danger-link" @click="confirmRemove(record)">
                <DeleteOutlined />
                删除
              </a>
            </a-space>
          </template>
          <template v-else-if="column.dataIndex === 'note'">
            {{ record.note || '—' }}
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新增参数</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title" :title="item.code">{{ item.code }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>名称</span>
                <b>{{ item.name }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>值</span>
                <b class="param-value">{{ item.value }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>备注</span>
                <b>{{ item.note || '—' }}</b>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" @click="openEdit(item)">
                <EditOutlined />
                编辑
              </a-button>
              <a-button size="small" danger @click="confirmRemove(item)">
                <DeleteOutlined />
                删除
              </a-button>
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

    <a-modal
      v-model:open="formOpen"
      :title="editingId === null ? '新增系统参数' : '编辑系统参数'"
      :confirm-loading="formLoading"
      width="640"
      ok-text="保存"
      cancel-text="取消"
      destroy-on-close
      @ok="submitForm"
    >
      <a-form layout="vertical">
        <a-form-item label="参数编码" required>
          <a-input
            v-model:value="form.code"
            :disabled="editingId !== null"
            placeholder="如 XFHJ_IS_REGISTER"
            allow-clear
          />
          <div class="form-hint">代码按编码读取，改名等于换了个参数，建议只新增不改名。</div>
        </a-form-item>
        <a-form-item label="参数名称" required>
          <a-input v-model:value="form.name" placeholder="页面上展示的名字" allow-clear />
        </a-form-item>
        <a-form-item label="参数值" required>
          <a-input v-model:value="form.value" placeholder="如 true / 123456" allow-clear />
        </a-form-item>
        <a-form-item label="备注">
          <a-textarea
            v-model:value="form.note"
            :auto-size="{ minRows: 2, maxRows: 4 }"
            placeholder="这个参数控制什么"
          />
        </a-form-item>
      </a-form>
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

.form-hint {
  color: var(--xf-text-secondary);
  font-size: var(--xf-font-size-sm);
}

.param-value {
  word-break: break-all;
  text-align: right;
}
</style>
